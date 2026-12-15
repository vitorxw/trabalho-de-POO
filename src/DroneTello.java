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
