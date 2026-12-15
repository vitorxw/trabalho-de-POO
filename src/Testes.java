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
