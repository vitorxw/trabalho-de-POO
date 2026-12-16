package missaotello;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.PortUnreachableException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Drone real. Traduz cada operação da interface Drone em um comando de texto do SDK do Tello,
 * envia por UDP para 192.168.10.1, porta 8889, e interpreta a resposta.
 *
 * Tempo entre um comando e outro:
 * 1. O Tello só responde "ok" depois de terminar o movimento. Por isso cada comando espera a
 *    resposta antes de o próximo ser enviado, com um limite de espera para cada tipo de comando.
 * 2. Depois de cada movimento confirmado (takeoff, forward, cw) o programa faz uma pausa,
 *    de 2 segundos por padrão, para o drone parar de balançar antes do próximo comando.
 * 3. O Tello pousa sozinho se ficar 15 segundos sem receber comando. A pausa fica sempre bem
 *    abaixo disso.
 *
 * Comunicação UDP adaptada de gnamingo/jTello (JTello.java). Ver README.
 */
public class DroneTello implements Drone {
    public static final String IP_PADRAO = "192.168.10.1";
    public static final int PORTA_PADRAO = 8889;

    /** Pausa depois de cada movimento confirmado, para o drone estabilizar. */
    public static final int PAUSA_PADRAO_MS = 2000;
    /** Maior pausa aceita: o Tello pousa sozinho depois de 15 s sem comandos. */
    public static final int PAUSA_MAXIMA_MS = 8000;

    // Limite de espera pela resposta de cada tipo de comando.
    private static final int LIMITE_CONSULTA_MS = 5000;          // command e battery? respondem na hora
    private static final int LIMITE_DECOLAR_POUSAR_MS = 15000;   // o ok chega depois de subir ou descer, uns 5 a 7 s
    private static final int LIMITE_MOVIMENTO_BASE_MS = 7000;    // forward e cw: 7 s mais o tempo do trajeto
    private static final int MS_POR_CM = 25;                      // 1 s a mais a cada 40 cm
    private static final int MS_POR_GRAU = 11;                    // 1 s a mais a cada 90 graus
    private static final int TENTATIVAS_COMMAND = 3;
    private static final int TENTATIVAS_BATERIA = 2;
    /** Depois de um comando sem resposta, espera um pouco uma resposta atrasada antes do próximo. */
    private static final int ESPERA_RESPOSTA_ATRASADA_MS = 1000;

    private final String ip;
    private final int porta, portaLocal, limiteFixoMs, pausaMs;
    private final Consumer<String> aviso;
    private volatile DatagramSocket socket; // usado pela missão e, ao fechar a janela, por outra thread
    private boolean ultimoSemResposta;
    private volatile boolean podeEstarNoAr;

    /** Tello real em 192.168.10.1, com a pausa padrão e mensagens no console. */
    public DroneTello() { this(PAUSA_PADRAO_MS, System.out::println); }

    /**
     * Tello real com outra pausa e outro destino para as mensagens, como a janela do programa.
     * O endereço pode ser trocado com -Dtello.ip=..., por exemplo para um Tello EDU em outra rede.
     */
    public DroneTello(int pausaMs, Consumer<String> aviso) {
        this(System.getProperty("tello.ip", IP_PADRAO), PORTA_PADRAO, PORTA_PADRAO, 0, pausaMs, aviso);
    }

    /**
     * Construtor completo. Os testes usam um Tello falso em 127.0.0.1 com limites curtos.
     * limiteFixoMs = 0 usa os limites do Tello real; portaLocal = 0 usa qualquer porta livre.
     */
    public DroneTello(String ip, int porta, int portaLocal, int limiteFixoMs, int pausaMs, Consumer<String> aviso) {
        if (pausaMs < 0 || pausaMs > PAUSA_MAXIMA_MS)
            throw new IllegalArgumentException("A pausa deve ser de 0 a " + PAUSA_MAXIMA_MS / 1000
                    + " s: o Tello pousa sozinho depois de 15 s sem comandos");
        this.ip = ip;
        this.porta = porta;
        this.portaLocal = portaLocal;
        this.limiteFixoMs = limiteFixoMs;
        this.pausaMs = pausaMs;
        this.aviso = aviso != null ? aviso : texto -> { };
    }

    public int getPausaMs() { return pausaMs; }

    // ------------------------------------------------------------ operações da interface Drone

    @Override public void conectar() throws FalhaDroneException {
        fecharSocket();
        try {
            socket = abrirSocket();
            socket.connect(InetAddress.getByName(ip), porta);
        } catch (IOException e) {
            throw new FalhaComunicacaoException("não foi possível abrir a comunicação UDP (" + e.getMessage()
                    + "). Confira se o computador está no Wi-Fi TELLO");
        }
        avisar("Conectando ao Tello em " + ip + ":" + porta + " pela porta local " + socket.getLocalPort());
        String resposta;
        try {
            resposta = enviarComTentativas("command", TENTATIVAS_COMMAND, LIMITE_CONSULTA_MS);
        } catch (FalhaComunicacaoException e) {
            fecharSocket(); // sem o modo SDK ativo, nenhum outro comando deve ser enviado
            throw new FalhaComunicacaoException("o drone não respondeu ao command em " + TENTATIVAS_COMMAND
                    + " tentativas (" + e.getMessage() + "). Confira se o computador está no Wi-Fi TELLO,"
                    + " se o drone está ligado, se o app do Tello está fechado e se o Java está liberado no Firewall");
        }
        if (!ehOk(resposta)) {
            fecharSocket();
            throw new FalhaDroneException("o drone respondeu \"" + resposta + "\" para command");
        }
    }

    @Override public int consultarBateria() throws FalhaDroneException {
        String resposta = enviarComTentativas("battery?", TENTATIVAS_BATERIA, LIMITE_CONSULTA_MS);
        try {
            int valor = (int) Math.round(Double.parseDouble(resposta));
            if (valor >= 0 && valor <= 100) return valor;
        } catch (NumberFormatException e) {
            // tratado abaixo
        }
        throw new FalhaDroneException("resposta inválida para battery?: \"" + resposta + "\"");
    }

    @Override public void decolar() throws FalhaDroneException {
        podeEstarNoAr = true; // sem resposta, o drone pode ter decolado
        try {
            exigirOk("takeoff", LIMITE_DECOLAR_POUSAR_MS, true);
        } catch (FalhaComunicacaoException e) {
            throw e;
        } catch (FalhaDroneException e) {
            podeEstarNoAr = false; // o drone respondeu erro, então não decolou
            throw e;
        }
    }

    @Override public void avancar(int cm) throws FalhaDroneException {
        if (cm < 20 || cm > 500) throw new FalhaDroneException("forward aceita de 20 a 500 cm, recebeu " + cm);
        exigirOk("forward " + cm, LIMITE_MOVIMENTO_BASE_MS + cm * MS_POR_CM, true);
    }

    @Override public void girarDireita(int graus) throws FalhaDroneException {
        if (graus < 1 || graus > 360) throw new FalhaDroneException("cw aceita de 1 a 360 graus, recebeu " + graus);
        exigirOk("cw " + graus, LIMITE_MOVIMENTO_BASE_MS + graus * MS_POR_GRAU, true);
    }

    @Override public void pousar() throws FalhaDroneException {
        exigirOk("land", LIMITE_DECOLAR_POUSAR_MS, false);
        podeEstarNoAr = false;
    }

    /**
     * Fecha a conexão. Se o drone ainda pode estar no ar, porque a decolagem foi enviada e o pouso
     * não foi confirmado, manda um land antes de fechar, por segurança.
     */
    @Override public void close() {
        DatagramSocket s = socket;
        if (s != null && !s.isClosed() && podeEstarNoAr) {
            avisar("Encerrando com o drone possivelmente no ar: enviando land por segurança.");
            try {
                byte[] dados = "land".getBytes(StandardCharsets.UTF_8);
                s.send(new DatagramPacket(dados, dados.length));
            } catch (IOException e) {
                avisar("Não foi possível enviar o land de segurança: " + e.getMessage());
            }
        }
        podeEstarNoAr = false;
        fecharSocket();
    }

    // ------------------------------------------------------------ envio e resposta

    private void exigirOk(String comando, int limiteMs, boolean pausarDepois) throws FalhaDroneException {
        String resposta = enviar(comando, limiteMs);
        if (!ehOk(resposta)) throw new FalhaDroneException("o drone respondeu \"" + resposta + "\" para " + comando);
        if (pausarDepois && pausaMs > 0) {
            avisar("   pausa de " + segundos(pausaMs) + " para o drone estabilizar");
            dormir(pausaMs);
        }
    }

    /** Só para comandos que podem ser repetidos sem risco: command e battery?. */
    private String enviarComTentativas(String comando, int tentativas, int limiteMs) throws FalhaDroneException {
        FalhaComunicacaoException ultima = null;
        for (int i = 1; i <= tentativas; i++) {
            try {
                return enviar(comando, limiteMs);
            } catch (FalhaComunicacaoException e) {
                ultima = e;
                if (i < tentativas) avisar("   tentando de novo (" + (i + 1) + " de " + tentativas + ")");
            }
        }
        throw ultima;
    }

    /** Envia um comando e espera a resposta. Movimentos nunca são repetidos aqui. */
    private String enviar(String comando, int limiteMs) throws FalhaDroneException {
        DatagramSocket s = socket;
        if (s == null || s.isClosed()) throw new FalhaDroneException("não conectado ao Tello");
        int limite = limiteFixoMs > 0 ? limiteFixoMs : limiteMs;
        try {
            descartarRespostasAtrasadas(s);
            byte[] dados = comando.getBytes(StandardCharsets.UTF_8);
            avisar("-> " + comando + "   (esperando a resposta por até " + segundos(limite) + ")");
            long inicio = System.nanoTime();
            s.send(new DatagramPacket(dados, dados.length));
            s.setSoTimeout(limite);
            DatagramPacket pacote = new DatagramPacket(new byte[1024], 1024);
            s.receive(pacote);
            long tempo = (System.nanoTime() - inicio) / 1000000;
            ultimoSemResposta = false;
            String resposta = limpar(pacote);
            avisar("<- " + resposta + "   em " + segundos(tempo));
            return resposta;
        } catch (SocketTimeoutException e) {
            ultimoSemResposta = true;
            avisar("xx sem resposta para " + comando + " em " + segundos(limite));
            throw new FalhaComunicacaoException("sem resposta para " + comando + " em " + segundos(limite));
        } catch (PortUnreachableException e) {
            ultimoSemResposta = true;
            throw new FalhaComunicacaoException("nenhum drone respondeu no endereço " + ip + ":" + porta);
        } catch (IOException e) {
            ultimoSemResposta = true;
            String motivo = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            throw new FalhaComunicacaoException("falha de rede ao enviar " + comando + ": " + motivo);
        }
    }

    /**
     * Joga fora respostas que chegaram atrasadas, para que um "ok" antigo não confirme o comando
     * seguinte. Se o último comando ficou sem resposta, espera um pouco mais por ela.
     */
    private void descartarRespostasAtrasadas(DatagramSocket s) throws IOException {
        s.setSoTimeout(ultimoSemResposta ? ESPERA_RESPOSTA_ATRASADA_MS : 50);
        try {
            while (true) {
                DatagramPacket pacote = new DatagramPacket(new byte[1024], 1024);
                s.receive(pacote);
                avisar("   resposta atrasada descartada: " + limpar(pacote));
            }
        } catch (SocketTimeoutException fim) {
            // nada mais na fila
        }
    }

    private DatagramSocket abrirSocket() throws SocketException {
        if (portaLocal > 0) {
            try {
                return new DatagramSocket(portaLocal);
            } catch (SocketException ocupada) {
                avisar("A porta local " + portaLocal + " está ocupada; usando outra porta livre.");
            }
        }
        return new DatagramSocket();
    }

    private void fecharSocket() {
        DatagramSocket s = socket;
        socket = null;
        if (s != null) s.close();
    }

    private static boolean ehOk(String resposta) { return resposta.equalsIgnoreCase("ok"); }

    /** Texto da resposta sem quebras de linha nem caracteres de controle. */
    private static String limpar(DatagramPacket pacote) {
        String texto = new String(pacote.getData(), 0, pacote.getLength(), StandardCharsets.UTF_8);
        return texto.replaceAll("\\p{Cntrl}", "").trim();
    }

    private void avisar(String texto) { aviso.accept(texto); }

    static String segundos(long ms) { return String.format(Locale.forLanguageTag("pt-BR"), "%.1f s", ms / 1000.0); }

    private static void dormir(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
