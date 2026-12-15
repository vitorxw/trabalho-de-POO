# Documento de testes

Cada teste abaixo tem uma explicação curta e o código para copiar e colar no terminal do Windows, o PowerShell. Abra o PowerShell dentro da pasta do projeto antes de começar. No final do documento está o código completo em Java do programa que esses testes executam.

## Antes de tudo

Este código compila o programa. Execute uma vez, antes dos testes.

```
javac -encoding UTF-8 -d out src/*.java
```

## Teste 1: missão válida

Este teste serve para mostrar que, com bateria de 80% e percurso de 100 por 60 centímetros, o drone simulado faz o retângulo completo e pousa.

```
"1","80","0","100","60","s" | java -cp out Main
```

## Teste 2: distância inválida

Este teste serve para mostrar que um lado de 10 centímetros é recusado, que o programa diz qual medida corrigir e que o drone não decola.

```
"1","80","0","100","10" | java -cp out Main
```

## Teste 3: bateria com 29%

Este teste serve para mostrar que, com 29% de bateria, a missão é recusada e o motivo aparece no relatório.

```
"1","29","0","100","60","s" | java -cp out Main
```

## Teste 4: bateria com 30%

Este teste serve para mostrar que, com 30% de bateria, a missão é permitida e executada até o fim.

```
"1","30","0","100","60","s" | java -cp out Main
```

## Teste 5: falha durante o voo

Este teste serve para mostrar o que acontece quando o segundo avanço fica sem resposta. O programa registra a ação como não confirmada, não repete o avanço, interrompe o percurso, tenta pousar e registra se o pouso foi confirmado.

```
"1","80","2","100","60","s" | java -cp out Main
```

## Teste 6: todos os testes automáticos

Este teste serve para rodar de uma vez os quatro cenários do enunciado e a comunicação com um Tello falso, que roda no próprio computador. Cada linha PASSOU indica um teste aprovado.

```
java -cp out Testes
```

## Teste 7: missão com o drone real

Este teste serve para executar a missão no Tello de verdade. Ligue o drone, conecte o computador à rede Wi-Fi dele, que começa com TELLO, e deixe a área livre. Não dá para colar os valores de uma vez porque o programa pede a confirmação da decolagem e ela deve ser digitada por uma pessoa.

Primeiro cole este código.

```
java -cp out Main
```

Depois digite os valores abaixo, um por vez, apertando Enter. O 2 escolhe o drone real e o 150 é o lado máximo, que deve ser trocado pelo valor definido pelo professor. O s confirma a decolagem.

```
2
150
100
60
s
```

## Teste 8: medida inválida com o drone real

Este teste serve para mostrar que, no modo real, uma medida acima do limite do professor é recusada antes de qualquer comando ser enviado ao drone. O drone não decola.

```
"2","150","200","60" | java -cp out Main
```

## Código completo em Java

O programa tem 14 arquivos na pasta src. Todos os atributos são privados e cada classe protege o próprio estado, que é o encapsulamento.

### Drone.java

Interface que é o contrato dos dois tipos de drone. Lista as seis operações que todo drone precisa ter.

```java
public interface Drone {
    void conectar() throws FalhaDroneException;
    int consultarBateria() throws FalhaDroneException;
    void decolar() throws FalhaDroneException;
    void avancar(int cm) throws FalhaDroneException;
    void girarDireita(int graus) throws FalhaDroneException;
    void pousar() throws FalhaDroneException;
}
```

### AcaoDeVoo.java

Classe abstrata de uma ação de voo. Cada ação especializada implementa o método executar, e é aí que acontece o polimorfismo.

```java
public abstract class AcaoDeVoo {
    public abstract void executar(Drone drone) throws FalhaDroneException;
    public String parametro() { return "-"; }
    public String nome() { return getClass().getSimpleName(); }
    @Override public String toString() { return nome() + " " + parametro(); }
}
```

### Decolar.java

Ação que pede ao drone que decole.

```java
public class Decolar extends AcaoDeVoo {
    @Override public void executar(Drone d) throws FalhaDroneException { d.decolar(); }
}
```

### Pousar.java

Ação que pede ao drone que pouse.

```java
public class Pousar extends AcaoDeVoo {
    @Override public void executar(Drone d) throws FalhaDroneException { d.pousar(); }
}
```

### Avancar.java

Ação de avançar. O construtor aceita só distâncias de 20 a 500 centímetros, e o atributo é privado e final.

```java
public class Avancar extends AcaoDeVoo {
    private final int cm;
    public Avancar(int cm) {
        if (cm < 20 || cm > 500) throw new IllegalArgumentException("Distância deve ser de 20 a 500 cm: " + cm);
        this.cm = cm;
    }
    @Override public void executar(Drone d) throws FalhaDroneException { d.avancar(cm); }
    @Override public String parametro() { return cm + " cm"; }
}
```

### GirarDireita.java

Ação de girar à direita. O construtor aceita só ângulos de 1 a 360 graus, e o atributo é privado e final.

```java
public class GirarDireita extends AcaoDeVoo {
    private final int graus;
    public GirarDireita(int graus) {
        if (graus < 1 || graus > 360) throw new IllegalArgumentException("Giro deve ser de 1 a 360 graus: " + graus);
        this.graus = graus;
    }
    @Override public void executar(Drone d) throws FalhaDroneException { d.girarDireita(graus); }
    @Override public String parametro() { return graus + " graus"; }
}
```

### FalhaDroneException.java

Exceção que indica que o drone recusou ou não conseguiu executar uma operação.

```java
/** O drone recusou ou não pôde executar uma operação. */
public class FalhaDroneException extends Exception {
    public FalhaDroneException(String mensagem) { super(mensagem); }
}
```

### FalhaComunicacaoException.java

Exceção que indica que o drone não respondeu, caso em que não se sabe se o comando foi executado.

```java
/** Sem resposta: não se sabe se o comando foi executado. */
public class FalhaComunicacaoException extends FalhaDroneException {
    public FalhaComunicacaoException(String mensagem) { super(mensagem); }
}
```

### Missao.java

Conhece o percurso, valida as medidas e executa a lista de ações chamando acao.executar, sem if ou switch para identificar a classe. O construtor é privado e a lista é imutável.

```java
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;

public class Missao {
    public static final int BATERIA_MINIMA = 30;
    private final List<AcaoDeVoo> acoes;

    private Missao(List<AcaoDeVoo> acoes) { this.acoes = Collections.unmodifiableList(new ArrayList<>(acoes)); }

    public static Missao retangulo(int comprimento, int largura, int maximo) {
        validar("comprimento", comprimento, maximo);
        validar("largura", largura, maximo);
        List<AcaoDeVoo> a = new ArrayList<>();
        a.add(new Decolar());
        for (int metade = 0; metade < 2; metade++) {
            a.add(new Avancar(comprimento));
            a.add(new GirarDireita(90));
            a.add(new Avancar(largura));
            a.add(new GirarDireita(90));
        }
        a.add(new Pousar());
        return new Missao(a);
    }

    private static void validar(String lado, int valor, int maximo) {
        int limite = Math.min(maximo, 500);
        if (valor < 20 || valor > limite)
            throw new IllegalArgumentException("Corrija a medida " + lado + ": " + valor
                    + " cm (permitido de 20 a " + limite + " cm)");
    }

    public List<AcaoDeVoo> getAcoes() { return acoes; }

    public boolean executar(Drone drone, RelatorioMissao relatorio) {
        try {
            drone.conectar();
            relatorio.registrar("Conectar", "-", "OK");
            int bateria = drone.consultarBateria();
            relatorio.registrar("ConsultarBateria", "-", bateria + "%");
            if (bateria < BATERIA_MINIMA) {
                relatorio.registrar("Missao", "-", "RECUSADA: bateria " + bateria + "% abaixo de " + BATERIA_MINIMA + "%");
                return false;
            }
        } catch (FalhaDroneException e) {
            relatorio.registrar("Preparacao", "-", "FALHA: " + e.getMessage());
            return false;
        }
        for (AcaoDeVoo acao : acoes) {
            try {
                acao.executar(drone);
                relatorio.registrar(acao.nome(), acao.parametro(), "OK");
            } catch (FalhaDroneException e) {
                String tipo = e instanceof FalhaComunicacaoException ? "NAO CONFIRMADA: " : "ERRO: ";
                relatorio.registrar(acao.nome(), acao.parametro(), tipo + e.getMessage());
                pousoDeEmergencia(drone, relatorio);
                return false;
            }
        }
        return true;
    }

    private void pousoDeEmergencia(Drone drone, RelatorioMissao relatorio) {
        try {
            new Pousar().executar(drone);
            relatorio.registrar("PousoDeEmergencia", "-", "CONFIRMADO");
        } catch (FalhaDroneException e) {
            relatorio.registrar("PousoDeEmergencia", "-", "NAO CONFIRMADO: " + e.getMessage());
        }
    }
}
```

### RelatorioMissao.java

Guarda o histórico com horário, ação, parâmetro e resultado, mostra na tela e salva em arquivo de texto separado por ponto e vírgula.

```java
import java.util.Collections;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class RelatorioMissao {
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final List<String> linhas = new ArrayList<>();

    public void registrar(String acao, String parametro, String resultado) {
        String linha = String.join(";", LocalDateTime.now().format(HORA), acao, parametro,
                resultado.replace(';', ','));
        linhas.add(linha);
        System.out.println(linha);
    }

    public List<String> getLinhas() { return Collections.unmodifiableList(new ArrayList<>(linhas)); }

    public void salvar(Path arquivo) throws IOException {
        List<String> saida = new ArrayList<>();
        saida.add("horario;acao;parametro;resultado");
        saida.addAll(linhas);
        Files.write(arquivo, saida);
    }
}
```

### DroneSimulado.java

Drone de mentira usado nos testes, com bateria configurável e a opção de deixar um avanço sem resposta.

```java
public class DroneSimulado implements Drone {
    private final int bateria;
    private final int avancoSemResposta; // 0 = nenhuma falha
    private double x, y, distancia;
    private int orientacao, avancos;
    private boolean conectado, voando;

    public DroneSimulado(int bateria) { this(bateria, 0); }

    public DroneSimulado(int bateria, int avancoSemResposta) {
        if (bateria < 0 || bateria > 100) throw new IllegalArgumentException("Bateria deve ser de 0 a 100");
        this.bateria = bateria;
        this.avancoSemResposta = avancoSemResposta;
    }

    @Override public void conectar() { conectado = true; }
    @Override public int consultarBateria() throws FalhaDroneException { exigir(conectado, "não conectado"); return bateria; }
    @Override public void decolar() throws FalhaDroneException {
        exigir(conectado && !voando, "não é possível decolar");
        voando = true;
    }
    @Override public void avancar(int cm) throws FalhaDroneException {
        exigir(voando, "drone no solo");
        if (++avancos == avancoSemResposta) throw new FalhaComunicacaoException("sem resposta (simulada)");
        x += cm * Math.cos(Math.toRadians(orientacao));
        y += cm * Math.sin(Math.toRadians(orientacao));
        distancia += cm;
    }
    @Override public void girarDireita(int graus) throws FalhaDroneException {
        exigir(voando, "drone no solo");
        orientacao = (orientacao + graus) % 360;
    }
    @Override public void pousar() throws FalhaDroneException {
        exigir(voando, "drone já está no solo");
        voando = false;
    }
    private void exigir(boolean condicao, String erro) throws FalhaDroneException {
        if (!condicao) throw new FalhaDroneException(erro);
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getDistancia() { return distancia; }
    public int getOrientacao() { return orientacao; }
    public boolean isVoando() { return voando; }
}
```

### DroneTello.java

Fala com o drone real. Envia os comandos de texto pelo protocolo UDP para 192.168.10.1, porta 8889, e exige a resposta ok. A comunicação foi baseada no projeto jTello, de GNAMINGO, disponível em https://github.com/gnamingo/jTello.

```java
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Comunicação UDP adaptada de gnamingo/jTello (JTello.java). Ver README. */
public class DroneTello implements Drone, AutoCloseable {
    private final String ip;
    private final int porta, portaLocal, timeoutMs;
    private DatagramSocket socket;

    public DroneTello() { this("192.168.10.1", 8889, 8889, 15000); }

    public DroneTello(String ip, int porta, int portaLocal, int timeoutMs) {
        this.ip = ip;
        this.porta = porta;
        this.portaLocal = portaLocal;
        this.timeoutMs = timeoutMs;
    }

    @Override public void conectar() throws FalhaDroneException {
        try {
            socket = new DatagramSocket(portaLocal);
            socket.connect(InetAddress.getByName(ip), porta);
        } catch (IOException e) {
            throw new FalhaComunicacaoException("não abriu o socket: " + e.getMessage());
        }
        exigirOk("command");
    }

    @Override public int consultarBateria() throws FalhaDroneException {
        String r = enviar("battery?");
        try {
            int valor = Integer.parseInt(r);
            if (valor >= 0 && valor <= 100) return valor;
        } catch (NumberFormatException e) { /* tratado abaixo */ }
        throw new FalhaDroneException("bateria inválida: " + r);
    }

    @Override public void decolar() throws FalhaDroneException { exigirOk("takeoff"); }
    @Override public void avancar(int cm) throws FalhaDroneException { exigirOk("forward " + cm); }
    @Override public void girarDireita(int graus) throws FalhaDroneException { exigirOk("cw " + graus); }
    @Override public void pousar() throws FalhaDroneException { exigirOk("land"); }

    private void exigirOk(String comando) throws FalhaDroneException {
        String r = enviar(comando);
        if (!r.equalsIgnoreCase("ok")) throw new FalhaDroneException(comando + " respondeu: " + r);
    }

    private String enviar(String comando) throws FalhaDroneException {
        if (socket == null) throw new FalhaDroneException("não conectado");
        try {
            descartarAtrasadas();
            byte[] dados = comando.getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(dados, dados.length));
            socket.setSoTimeout(timeoutMs);
            DatagramPacket resposta = new DatagramPacket(new byte[1024], 1024);
            socket.receive(resposta);
            return new String(resposta.getData(), 0, resposta.getLength(), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            throw new FalhaComunicacaoException("sem resposta para " + comando);
        }
    }

    /** Evita que um "ok" atrasado confirme o comando seguinte. */
    private void descartarAtrasadas() throws IOException {
        socket.setSoTimeout(100);
        try {
            while (true) socket.receive(new DatagramPacket(new byte[1024], 1024));
        } catch (SocketTimeoutException fim) { /* fila vazia */ }
    }

    @Override public void close() { if (socket != null) socket.close(); }
}
```

### Main.java

Ponto de entrada. Escolhe o modo uma única vez, faz todas as perguntas antes do voo e pede confirmação antes de decolar.

```java
import java.nio.file.Paths;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws IOException {
        Scanner in = new Scanner(System.in);
        RelatorioMissao relatorio = new RelatorioMissao();
        Drone drone = null;
        try {
            int modo = ler(in, "Modo (1 = simulado, 2 = Tello real): ");
            int maximo = 500;
            if (modo == 1) {
                int bateria = ler(in, "Bateria simulada (%): ");
                int falha = ler(in, "Avanço sem resposta (0 = nenhum): ");
                drone = new DroneSimulado(bateria, falha);
            } else if (modo == 2) {
                maximo = ler(in, "Lado máximo permitido pelo professor (cm): ");
                drone = new DroneTello();
            } else throw new IllegalArgumentException("Modo inválido");

            Missao missao = Missao.retangulo(ler(in, "Comprimento (cm): "), ler(in, "Largura (cm): "), maximo);
            System.out.println("Sequência planejada:");
            missao.getAcoes().forEach(a -> System.out.println("  " + a));
            System.out.print("Confirmar decolagem? (s/n): ");
            if (in.next().equalsIgnoreCase("s")) {
                boolean ok = missao.executar(drone, relatorio);
                System.out.println(ok ? "Missão concluída." : "Missão não concluída.");
            } else relatorio.registrar("Missao", "-", "CANCELADA pelo operador");
        } catch (IllegalArgumentException e) {
            relatorio.registrar("Validacao", "-", "RECUSADA: " + e.getMessage());
        } finally {
            if (drone instanceof DroneTello) ((DroneTello) drone).close();
            relatorio.salvar(Paths.get("relatorio_" + System.currentTimeMillis() + ".csv"));
        }
    }

    private static int ler(Scanner in, String pergunta) {
        System.out.print(pergunta);
        String texto = in.next();
        try { return Integer.parseInt(texto); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Número inteiro inválido: " + texto); }
    }
}
```

### Testes.java

Executa os cenários do enunciado e testa a comunicação contra um Tello falso que roda no próprio computador.

```java
import java.net.*;
import java.util.ArrayList;
import java.util.List;

public class Testes {
    static void verificar(boolean c, String nome) {
        if (!c) throw new AssertionError("FALHOU: " + nome);
        System.out.println(">>> PASSOU: " + nome);
    }

    public static void main(String[] args) throws Exception {
        Missao m = Missao.retangulo(100, 60, 500);

        DroneSimulado d = new DroneSimulado(80);
        verificar(m.executar(d, new RelatorioMissao()) && d.getDistancia() == 320
                && Math.hypot(d.getX(), d.getY()) < 0.001 && d.getOrientacao() == 0 && !d.isVoando(), "missão válida");

        try { Missao.retangulo(100, 10, 500); verificar(false, "distância inválida"); }
        catch (IllegalArgumentException e) { verificar(e.getMessage().contains("largura"), "distância inválida"); }

        RelatorioMissao r = new RelatorioMissao();
        verificar(!m.executar(new DroneSimulado(29), r) && r.getLinhas().toString().contains("RECUSADA"), "bateria 29%");
        verificar(m.executar(new DroneSimulado(30), new RelatorioMissao()), "bateria 30%");

        r = new RelatorioMissao();
        d = new DroneSimulado(80, 2);
        verificar(!m.executar(d, r) && r.getLinhas().toString().contains("NAO CONFIRMADA")
                && r.getLinhas().toString().contains("CONFIRMADO") && d.getDistancia() == 100 && !d.isVoando(),
                "falha no segundo avanço");

        // Tello falso em localhost: testa o UDP sem o drone
        List<String> recebidos = new ArrayList<>();
        try (DatagramSocket falso = new DatagramSocket(0)) {
            Thread t = new Thread(() -> {
                try {
                    while (true) {
                        DatagramPacket p = new DatagramPacket(new byte[100], 100);
                        falso.receive(p);
                        String cmd = new String(p.getData(), 0, p.getLength());
                        recebidos.add(cmd);
                        byte[] resp = (cmd.equals("battery?") ? "75\r\n" : "ok").getBytes();
                        falso.send(new DatagramPacket(resp, resp.length, p.getSocketAddress()));
                    }
                } catch (Exception fim) { /* socket fechado */ }
            });
            t.start();
            try (DroneTello tello = new DroneTello("127.0.0.1", falso.getLocalPort(), 0, 2000)) {
                verificar(m.executar(tello, new RelatorioMissao()), "missão por UDP");
            }
        }
        verificar(recebidos.equals(java.util.Arrays.asList("command", "battery?", "takeoff", "forward 100", "cw 90", "forward 60",
                "cw 90", "forward 100", "cw 90", "forward 60", "cw 90", "land")), "comandos do SDK na ordem");
    }
}
```
