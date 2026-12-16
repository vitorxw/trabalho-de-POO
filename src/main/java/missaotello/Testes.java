package missaotello;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Testes de aceitação do enunciado e testes da comunicação com o Tello.
 * Os testes de UDP usam um Tello falso no próprio computador, que pode atrasar, perder ou
 * recusar respostas. Assim dá para conferir o tratamento de tempo sem o drone.
 */
public class Testes {
    static void verificar(boolean condicao, String nome) {
        if (!condicao) throw new AssertionError("FALHOU: " + nome);
        System.out.println(">>> PASSOU: " + nome);
    }

    public static void main(String[] args) throws Exception {
        Missao m = Missao.retangulo(100, 60, 500);

        // ---- Os quatro cenários do enunciado, com o drone simulado

        DroneSimulado d = new DroneSimulado(80);
        verificar(m.executar(d, new RelatorioMissao()) && d.getDistancia() == 320
                && Math.hypot(d.getX(), d.getY()) < 0.001 && d.getOrientacao() == 0 && !d.isVoando(), "missão válida");

        try {
            Missao.retangulo(100, 10, 500);
            verificar(false, "distância inválida");
        } catch (IllegalArgumentException e) {
            verificar(e.getMessage().contains("largura"), "distância inválida");
        }

        RelatorioMissao r = new RelatorioMissao();
        verificar(!m.executar(new DroneSimulado(29), r) && contem(r, "RECUSADA: bateria 29%"), "bateria 29%");
        verificar(m.executar(new DroneSimulado(30), new RelatorioMissao()), "bateria 30%");

        r = new RelatorioMissao();
        d = new DroneSimulado(80, 2);
        verificar(!m.executar(d, r) && contem(r, ";Avancar;60 cm;NAO CONFIRMADA")
                && contem(r, ";PousoDeEmergencia;-;CONFIRMADO") && d.getDistancia() == 100 && !d.isVoando(),
                "falha no segundo avanço");

        // ---- Pousar agora: o operador interrompe a missão durante o primeiro avanço

        r = new RelatorioMissao();
        DroneSimulado simulado = new DroneSimulado(80);
        Drone interrompe = new Drone() {
            public void conectar() { simulado.conectar(); }
            public int consultarBateria() throws FalhaDroneException { return simulado.consultarBateria(); }
            public void decolar() throws FalhaDroneException { simulado.decolar(); }
            public void avancar(int cm) throws FalhaDroneException { m.interromper(); simulado.avancar(cm); }
            public void girarDireita(int graus) throws FalhaDroneException { simulado.girarDireita(graus); }
            public void pousar() throws FalhaDroneException { simulado.pousar(); }
        };
        verificar(!m.executar(interrompe, r) && contem(r, ";Missao;-;INTERROMPIDA") && contem(r, ";PousoDeEmergencia;-;CONFIRMADO")
                && simulado.getDistancia() == 100 && !simulado.isVoando(), "pousar agora termina o movimento e pousa");

        // ---- Comunicação UDP com um Tello falso

        try (TelloFalso falso = new TelloFalso(TelloFalso.NORMAL);
             DroneTello tello = falso.drone(2000, 0)) {
            verificar(m.executar(tello, new RelatorioMissao()), "missão por UDP");
            verificar(falso.recebidos().equals(Arrays.asList("command", "battery?", "takeoff", "forward 100", "cw 90",
                    "forward 60", "cw 90", "forward 100", "cw 90", "forward 60", "cw 90", "land")), "comandos do SDK na ordem");
        }

        try (TelloFalso falso = new TelloFalso(TelloFalso.NORMAL);
             DroneTello tello = falso.drone(2000, 150)) {
            verificar(m.executar(tello, new RelatorioMissao()) && falso.menorIntervaloAposMovimentoMs() >= 140,
                    "pausa depois de cada movimento antes do próximo comando");
        }

        try (TelloFalso falso = new TelloFalso((comando, vez) ->
                comando.equals("command") && vez == 1 ? null : TelloFalso.NORMAL.responder(comando, vez));
             DroneTello tello = falso.drone(300, 0)) {
            verificar(m.executar(tello, new RelatorioMissao())
                    && falso.recebidos().subList(0, 3).equals(Arrays.asList("command", "command", "battery?")),
                    "command repetido quando a primeira tentativa fica sem resposta");
        }

        r = new RelatorioMissao();
        try (TelloFalso falso = new TelloFalso((comando, vez) -> {
                if (comando.equals("forward 60")) return new Resposta("ok", 700);  // chega depois do limite
                if (comando.equals("land")) return null;                          // pouso sem resposta
                return TelloFalso.NORMAL.responder(comando, vez);
             })) {
            DroneTello tello = falso.drone(400, 0);
            boolean concluiu = m.executar(tello, r);
            verificar(!concluiu && contem(r, ";Avancar;60 cm;NAO CONFIRMADA") && contem(r, ";PousoDeEmergencia;-;NAO CONFIRMADO")
                    && Collections.frequency(falso.recebidos(), "forward 60") == 1,
                    "ok atrasado não confirma o pouso e o avanço não é repetido");
            tello.close();
            Thread.sleep(200);
            List<String> recebidos = falso.recebidos();
            verificar(recebidos.get(recebidos.size() - 1).equals("land") && Collections.frequency(recebidos, "land") == 2,
                    "land de segurança ao fechar com o drone possivelmente no ar");
        }

        r = new RelatorioMissao();
        try (TelloFalso falso = new TelloFalso((comando, vez) ->
                comando.equals("takeoff") ? new Resposta("error No valid imu", 0)
                        : comando.equals("land") ? new Resposta("error", 0) : TelloFalso.NORMAL.responder(comando, vez));
             DroneTello tello = falso.drone(300, 0)) {
            verificar(!m.executar(tello, r) && contem(r, ";Decolar;-;ERRO") && contem(r, "No valid imu")
                    && !falso.recebidos().contains("forward 100") && falso.recebidos().contains("land"),
                    "erro do drone na decolagem para a missão");
        }

        r = new RelatorioMissao();
        try (TelloFalso falso = new TelloFalso((comando, vez) ->
                comando.equals("battery?") ? new Resposta("error", 0) : TelloFalso.NORMAL.responder(comando, vez));
             DroneTello tello = falso.drone(300, 0)) {
            verificar(!m.executar(tello, r) && contem(r, ";Preparacao;-;FALHA") && !falso.recebidos().contains("takeoff"),
                    "bateria com resposta inválida impede a decolagem");
        }

        // ---- Relatório gravado em arquivo

        r = new RelatorioMissao();
        m.executar(new DroneSimulado(80), r);
        Path pasta = Files.createTempDirectory("relatorios");
        Path arquivo = r.salvarNaPasta(pasta);
        List<String> gravado = Files.readAllLines(arquivo, StandardCharsets.UTF_8);
        verificar(gravado.get(0).replace("﻿", "").equals(RelatorioMissao.CABECALHO) && gravado.size() == 13
                && gravado.get(3).split(";").length == 5, "relatório CSV com cabeçalho e duração de cada etapa");
        Files.delete(arquivo);
        Files.delete(pasta);
    }

    private static boolean contem(RelatorioMissao r, String texto) {
        for (String linha : r.getLinhas()) if (linha.contains(texto)) return true;
        return false;
    }

    /** O que o Tello falso responde: o texto e depois de quantos milissegundos. */
    static final class Resposta {
        final String texto;
        final int atrasoMs;

        Resposta(String texto, int atrasoMs) {
            this.texto = texto;
            this.atrasoMs = atrasoMs;
        }
    }

    /** Decide a resposta para um comando. vez conta quantas vezes esse comando já chegou. null = não responder. */
    interface Regra { Resposta responder(String comando, int vez); }

    /** Tello de mentira em 127.0.0.1: recebe os comandos por UDP e responde como o drone. */
    static final class TelloFalso implements AutoCloseable {
        static final Regra NORMAL = (comando, vez) -> new Resposta(comando.equals("battery?") ? "75\r\n" : "ok", 0);
        private static final List<String> MOVIMENTOS = Arrays.asList("takeoff", "forward", "cw");

        private final DatagramSocket socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
        private final List<String> recebidos = Collections.synchronizedList(new ArrayList<String>());
        private final List<Long> chegadas = Collections.synchronizedList(new ArrayList<Long>());
        private final List<Long> respostas = Collections.synchronizedList(new ArrayList<Long>());
        private final long criadoEm = System.nanoTime();

        TelloFalso(Regra regra) throws Exception {
            Thread escuta = new Thread(() -> {
                try {
                    while (true) {
                        DatagramPacket p = new DatagramPacket(new byte[100], 100);
                        socket.receive(p);
                        String comando = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                        int vez = Collections.frequency(recebidos, comando) + 1;
                        chegadas.add(agora());
                        recebidos.add(comando);
                        Resposta resposta = regra.responder(comando, vez);
                        respostas.add(resposta == null ? -1L : 0L);
                        if (resposta != null) responder(resposta, p, recebidos.size() - 1);
                    }
                } catch (Exception fim) {
                    // socket fechado
                }
            });
            escuta.setDaemon(true);
            escuta.start();
        }

        private void responder(Resposta resposta, DatagramPacket origem, int indice) {
            Thread envio = new Thread(() -> {
                try {
                    if (resposta.atrasoMs > 0) Thread.sleep(resposta.atrasoMs);
                    byte[] dados = resposta.texto.getBytes(StandardCharsets.UTF_8);
                    respostas.set(indice, agora());
                    socket.send(new DatagramPacket(dados, dados.length, origem.getSocketAddress()));
                } catch (Exception fim) {
                    // socket fechado
                }
            });
            envio.setDaemon(true);
            envio.start();
        }

        /** Instante em nanossegundos desde a criação, sempre maior que zero. */
        private long agora() { return System.nanoTime() - criadoEm + 1; }

        DroneTello drone(int limiteMs, int pausaMs) {
            return new DroneTello("127.0.0.1", socket.getLocalPort(), 0, limiteMs, pausaMs, null);
        }

        List<String> recebidos() { return new ArrayList<>(recebidos); }

        /** Menor tempo entre o ok de um movimento e a chegada do comando seguinte. */
        long menorIntervaloAposMovimentoMs() {
            long menor = Long.MAX_VALUE;
            for (int i = 1; i < recebidos.size(); i++) {
                String anterior = recebidos.get(i - 1).split(" ")[0];
                if (MOVIMENTOS.contains(anterior) && respostas.get(i - 1) > 0)
                    menor = Math.min(menor, (chegadas.get(i) - respostas.get(i - 1)) / 1000000);
            }
            return menor;
        }

        @Override public void close() { socket.close(); }
    }
}
