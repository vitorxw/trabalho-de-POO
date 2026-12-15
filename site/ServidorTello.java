import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Back end do site Missão Tello 3D.
 *
 * Roda as classes Java do trabalho (Missao, AcaoDeVoo, Drone, DroneSimulado, DroneTello, RelatorioMissao, Testes)
 * e devolve a missão como uma lista de passos em JSON. O site só desenha esses passos.
 * Este servidor nunca fala com o drone de verdade: no modo 2 a classe DroneTello conversa por UDP
 * com um Tello falso criado dentro do próprio servidor.
 *
 * Uso, na pasta do projeto, depois de compilar as classes para a pasta out:
 *   java -cp out ServidorTello.java
 *   java -cp out ServidorTello.java --porta 9000 --pagina dist/index.html
 *   java -cp out ServidorTello.java --publico      (aceita outros aparelhos da mesma rede)
 */
public class ServidorTello {
    private static final Object TRAVA = new Object();
    private static final PrintStream NULO = new PrintStream(OutputStream.nullOutputStream());
    private static final int MAX_CORPO = 64 * 1024;
    private static final int MAX_VALORES = 40;
    private static final int MAX_LINHAS = 200;

    private static boolean publico;
    private static Path pagina;

    public static void main(String[] args) throws Exception {
        int porta = 8080;
        String caminho = null;
        /* em hospedagem (Vercel, Render) a porta vem na variável PORT e o acesso é público */
        String portaAmbiente = System.getenv("PORT");
        if (portaAmbiente != null && !portaAmbiente.isBlank()) { porta = Integer.parseInt(portaAmbiente.trim()); publico = true; }
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--porta" -> porta = Integer.parseInt(args[++i]);
                case "--pagina" -> caminho = args[++i];
                case "--publico" -> publico = true;
                default -> { System.err.println("Opção desconhecida: " + args[i]); return; }
            }
        }
        pagina = acharPagina(caminho);

        InetAddress endereco = publico ? InetAddress.getByName("0.0.0.0") : InetAddress.getLoopbackAddress();
        HttpServer http = HttpServer.create(new InetSocketAddress(endereco, porta), 0);
        http.createContext("/api/saude", ServidorTello::saude);
        http.createContext("/api/missao", ServidorTello::missao);
        http.createContext("/api/autoteste", ServidorTello::autoteste);
        http.createContext("/", ServidorTello::raiz);
        http.setExecutor(Executors.newFixedThreadPool(4));
        http.start();

        System.out.println("Missao Tello 3D, back end em Java no ar.");
        System.out.println("  Abra no navegador: http://localhost:" + porta + "/");
        if (pagina == null) System.out.println("  Aviso: coloque o index.html do site nesta pasta, ou use --pagina caminho/index.html");
        System.out.println("  Pagina servida: " + (pagina == null ? "nenhuma (so a API)" : pagina.toAbsolutePath()));
        if (publico) System.out.println("  Modo publico: outros aparelhos da rede podem abrir pelo IP deste computador.");
        System.out.println("  Para parar: Ctrl+C");
    }

    private static Path acharPagina(String pedido) {
        List<String> candidatos = new ArrayList<>();
        if (pedido != null) candidatos.add(pedido);
        candidatos.addAll(List.of("index.html", "dist/index.html", "site/index.html", "missao-tello-3d.html"));
        for (String c : candidatos) {
            Path p = Path.of(c);
            if (Files.isRegularFile(p)) return p;
        }
        return null;
    }

    /* ---------------- HTTP ---------------- */

    private static boolean hostPermitido(HttpExchange t) {
        if (publico) return true;
        String h = t.getRequestHeaders().getFirst("Host");
        if (h == null) return false;
        h = h.toLowerCase(Locale.ROOT);
        return h.startsWith("localhost") || h.startsWith("127.0.0.1") || h.startsWith("[::1]");
    }

    private static void cors(HttpExchange t) {
        Headers h = t.getResponseHeaders();
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        h.set("Access-Control-Allow-Headers", "Content-Type");
        h.set("Access-Control-Allow-Private-Network", "true");
        h.set("Cache-Control", "no-store");
    }

    private static void responder(HttpExchange t, int codigo, String tipo, byte[] corpo) throws IOException {
        cors(t);
        t.getResponseHeaders().set("Content-Type", tipo);
        t.sendResponseHeaders(codigo, corpo.length == 0 ? -1 : corpo.length);
        if (corpo.length > 0) try (OutputStream o = t.getResponseBody()) { o.write(corpo); }
        t.close();
    }

    private static void json(HttpExchange t, int codigo, String texto) throws IOException {
        responder(t, codigo, "application/json; charset=utf-8", texto.getBytes(StandardCharsets.UTF_8));
    }

    private static void saude(HttpExchange t) throws IOException {
        if (!hostPermitido(t)) { json(t, 403, "{\"erro\":\"host não permitido\"}"); return; }
        if (t.getRequestMethod().equals("OPTIONS")) { responder(t, 204, "text/plain", new byte[0]); return; }
        json(t, 200, "{\"ok\":true,\"servidor\":\"ServidorTello\",\"java\":" + str(System.getProperty("java.version")) + "}");
    }

    /** Roda três missões com as classes reais e mostra se o resultado é o esperado. Serve para conferir a hospedagem. */
    private static void autoteste(HttpExchange t) throws IOException {
        if (!hostPermitido(t)) { json(t, 403, "{\"erro\":\"host não permitido\"}"); return; }
        List<String> r = new ArrayList<>();
        synchronized (TRAVA) {
            String m1 = String.join(",", rodarMain(List.of("1", "80", "0", "100", "60", "s")));
            String m2 = String.join(",", rodarMain(List.of("2", "150", "100", "60", "s")));
            String m5 = String.join(",", rodarMain(List.of("1", "80", "2", "100", "60", "s")));
            String su = String.join(",", rodarSuite());
            r.add("\"modo1_missao_valida\":" + m1.contains("\"ok\":true"));
            r.add("\"modo2_udp_tello_falso\":" + m2.contains("\"ok\":true"));
            r.add("\"falha_tratada\":" + (m5.contains("NAO CONFIRMADA") && m5.contains("\"PousoDeEmergencia\",\"-\",\"CONFIRMADO\"")));
            r.add("\"classe_testes\":" + su.contains("7 verificações passaram."));
        }
        json(t, 200, "{" + String.join(",", r) + ",\"java\":" + str(System.getProperty("java.version")) + "}");
    }

    private static void raiz(HttpExchange t) throws IOException {
        if (!hostPermitido(t)) { json(t, 403, "{\"erro\":\"host não permitido\"}"); return; }
        String caminho = t.getRequestURI().getPath();
        if (t.getRequestMethod().equals("OPTIONS")) { responder(t, 204, "text/plain", new byte[0]); return; }
        if (caminho.equals("/favicon.ico")) { responder(t, 204, "image/x-icon", new byte[0]); return; }
        if (!caminho.equals("/") && !caminho.equals("/index.html")) { json(t, 404, "{\"erro\":\"não encontrado\"}"); return; }
        if (pagina == null) {
            responder(t, 200, "text/plain; charset=utf-8",
                    "Servidor no ar, mas a página não foi encontrada. Use --pagina caminho/index.html".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String html = Files.readString(pagina, StandardCharsets.UTF_8)
                .replace("<meta name=\"motor\" content=\"navegador\">", "<meta name=\"motor\" content=\"java\">");
        responder(t, 200, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    private static void missao(HttpExchange t) throws IOException {
        if (!hostPermitido(t)) { json(t, 403, "{\"erro\":\"host não permitido\"}"); return; }
        if (t.getRequestMethod().equals("OPTIONS")) { responder(t, 204, "text/plain", new byte[0]); return; }
        if (!t.getRequestMethod().equals("POST")) { json(t, 405, "{\"erro\":\"use POST\"}"); return; }
        byte[] corpo;
        try (InputStream in = t.getRequestBody()) { corpo = in.readNBytes(MAX_CORPO + 1); }
        if (corpo.length > MAX_CORPO) { json(t, 413, "{\"erro\":\"pedido grande demais\"}"); return; }
        try {
            Object raiz = new Json(new String(corpo, StandardCharsets.UTF_8)).ler();
            if (!(raiz instanceof Map<?, ?> m)) throw new IllegalArgumentException("esperava um objeto JSON");
            Object tipo = m.get("tipo");
            List<String> passos;
            synchronized (TRAVA) {
                if ("main".equals(tipo)) passos = rodarMain(textos(m.get("tokens"), MAX_VALORES));
                else if ("sdk".equals(tipo)) passos = rodarSdk(textos(m.get("linhas"), MAX_LINHAS));
                else if ("suite".equals(tipo)) passos = rodarSuite();
                else throw new IllegalArgumentException("tipo desconhecido");
            }
            json(t, 200, "{\"passos\":[" + String.join(",", passos) + "]}");
        } catch (IllegalArgumentException e) {
            json(t, 400, "{\"erro\":" + str(e.getMessage()) + "}");
        } catch (Exception e) {
            json(t, 500, "{\"erro\":" + str("falha interna: " + e) + "}");
        }
    }

    private static List<String> textos(Object o, int maximo) {
        if (!(o instanceof List<?> l)) throw new IllegalArgumentException("esperava uma lista");
        if (l.size() > maximo) throw new IllegalArgumentException("itens demais (máximo " + maximo + ")");
        List<String> r = new ArrayList<>();
        for (Object x : l) {
            String s = x instanceof Double d && d == Math.rint(d) ? String.valueOf(d.longValue()) : String.valueOf(x);
            if (s.length() > 200) throw new IllegalArgumentException("valor grande demais");
            r.add(s);
        }
        return r;
    }

    /* ---------------- passos em JSON ---------------- */

    static String str(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> { if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.append('"').toString();
    }
    static String out(String cls, String texto) {
        return "{\"t\":\"out\"" + (cls == null ? "" : ",\"cls\":" + str(cls)) + ",\"text\":" + str(texto) + "}";
    }
    static String pergunta(String texto, String valor) { return "{\"t\":\"pergunta\",\"texto\":" + str(texto) + ",\"valor\":" + str(valor) + "}"; }
    static String rel(String acao, String param, String res) { return "{\"t\":\"rel\",\"l\":[" + str(acao) + "," + str(param) + "," + str(res) + "]}"; }
    static String bat(int v) { return "{\"t\":\"bat\",\"v\":" + v + "}"; }
    static String mov(String cmd, String r) { return "{\"t\":\"mov\",\"cmd\":" + str(cmd) + ",\"r\":" + (r == null ? "null" : str(r)) + (r == null ? ",\"espera\":1400" : "") + "}"; }
    static String fim(Boolean ok) { return "{\"t\":\"fim\",\"ok\":" + (ok == null ? "null" : ok) + "}"; }
    static String plano(List<double[]> pts) {
        StringBuilder b = new StringBuilder("{\"t\":\"plano\",\"pts\":[");
        for (int i = 0; i < pts.size(); i++) {
            if (i > 0) b.append(',');
            b.append('[').append(num(pts.get(i)[0])).append(',').append(num(pts.get(i)[1])).append(']');
        }
        return b.append("]}").toString();
    }
    static String num(double v) {
        double r = Math.round(v * 1000) / 1000.0;
        if (r == 0) r = 0;
        return r == Math.rint(r) ? String.valueOf((long) r) : String.valueOf(r);
    }

    /* ---------------- drone com registro dos comandos ---------------- */

    /** Envolve um Drone de verdade e anota cada comando do SDK enviado a ele. */
    static class DroneRastreado implements Drone {
        private final Drone real;
        private final List<String> passos;
        DroneRastreado(Drone real, List<String> passos) { this.real = real; this.passos = passos; }
        @Override public void conectar() throws FalhaDroneException { real.conectar(); passos.add(mov("command", "ok")); }
        @Override public int consultarBateria() throws FalhaDroneException {
            int b = real.consultarBateria();
            passos.add(bat(b));
            passos.add(mov("battery?", String.valueOf(b)));
            return b;
        }
        @Override public void decolar() throws FalhaDroneException { real.decolar(); passos.add(mov("takeoff", "ok")); }
        @Override public void avancar(int cm) throws FalhaDroneException {
            try { real.avancar(cm); passos.add(mov("forward " + cm, "ok")); }
            catch (FalhaComunicacaoException e) { passos.add(mov("forward " + cm, null)); throw e; }
        }
        @Override public void girarDireita(int g) throws FalhaDroneException { real.girarDireita(g); passos.add(mov("cw " + g, "ok")); }
        @Override public void pousar() throws FalhaDroneException { real.pousar(); passos.add(mov("land", "ok")); }
    }

    /** O relatório de verdade, que também entrega cada linha como passo. */
    static class RelatorioPassos extends RelatorioMissao {
        private final List<String> passos;
        RelatorioPassos(List<String> passos) { this.passos = passos; }
        @Override public void registrar(String acao, String parametro, String resultado) {
            PrintStream antes = System.out;
            System.setOut(NULO);
            try { super.registrar(acao, parametro, resultado); } finally { System.setOut(antes); }
            List<String> linhas = getLinhas();
            String[] c = linhas.get(linhas.size() - 1).split(";", 4);
            passos.add(rel(c[1], c[2], c[3]));
        }
    }

    /** Tello falso em UDP local, no mesmo molde do teste automático do trabalho. */
    static class TelloFalso implements AutoCloseable {
        final DatagramSocket socket;
        private final int bateria;
        TelloFalso(int bateria) throws IOException {
            this.socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
            this.bateria = bateria;
            Thread t = new Thread(() -> {
                try {
                    while (true) {
                        DatagramPacket p = new DatagramPacket(new byte[100], 100);
                        socket.receive(p);
                        String cmd = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                        byte[] r = (cmd.equals("battery?") ? bateria + "\r\n" : "ok").getBytes(StandardCharsets.UTF_8);
                        socket.send(new DatagramPacket(r, r.length, p.getSocketAddress()));
                    }
                } catch (Exception fim) { /* socket fechado */ }
            }, "tello-falso");
            t.setDaemon(true);
            t.start();
        }
        int porta() { return socket.getLocalPort(); }
        @Override public void close() { socket.close(); }
    }

    /* ---------------- fluxo do Main ---------------- */

    static class Faltou extends RuntimeException { Faltou(String m) { super(m); } }

    static List<String> rodarMain(List<String> tokens) {
        List<String> passos = new ArrayList<>();
        Deque<String> fila = new ArrayDeque<>(tokens);
        RelatorioMissao relatorio = new RelatorioPassos(passos);
        Drone drone = null;
        TelloFalso falso = null;
        Boolean ok = null;
        try {
            int modo = lerInt(fila, passos, "Modo (1 = simulado, 2 = Tello real): ");
            int maximo = 500;
            if (modo == 1) {
                int bateria = lerInt(fila, passos, "Bateria simulada (%): ");
                int falha = lerInt(fila, passos, "Avanço sem resposta (0 = nenhum): ");
                drone = new DroneRastreado(new DroneSimulado(bateria, falha), passos);
            } else if (modo == 2) {
                maximo = lerInt(fila, passos, "Lado máximo permitido pelo professor (cm): ");
                falso = new TelloFalso(87);
                drone = new DroneRastreado(new DroneTello("127.0.0.1", falso.porta(), 0, 2000), passos);
                passos.add(out("dica", "Neste site o modo 2 usa um Tello simulado, com 87% de bateria. O drone de verdade fica na Central de testes."));
            } else throw new IllegalArgumentException("Modo inválido");

            Missao missao = Missao.retangulo(lerInt(fila, passos, "Comprimento (cm): "), lerInt(fila, passos, "Largura (cm): "), maximo);
            passos.add(out(null, "Sequência planejada:"));
            missao.getAcoes().forEach(a -> passos.add(out(null, "  " + a)));
            passos.add(plano(rota(missao)));
            String resp = ler(fila, passos, "Confirmar decolagem? (s/n): ");
            if (resp.equalsIgnoreCase("s")) {
                ok = missao.executar(drone, relatorio);
                passos.add(out(null, ok ? "Missão concluída." : "Missão não concluída."));
            } else relatorio.registrar("Missao", "-", "CANCELADA pelo operador");
        } catch (IllegalArgumentException e) {
            relatorio.registrar("Validacao", "-", "RECUSADA: " + e.getMessage());
        } catch (Faltou e) {
            passos.add(out("dica", "Faltou um valor: o programa perguntaria \"" + e.getMessage().trim()
                    + "\". Complete o teste ou use o formulário Montar teste."));
        } catch (IOException e) {
            passos.add(out("err", "Erro ao criar o Tello falso: " + e.getMessage()));
        } finally {
            if (drone instanceof DroneRastreado r && r.real instanceof DroneTello tello) tello.close();
            if (falso != null) falso.close();
        }
        passos.add(fim(ok));
        return passos;
    }

    private static String ler(Deque<String> fila, List<String> passos, String pergunta) {
        if (fila.isEmpty()) throw new Faltou(pergunta);
        String v = fila.poll();
        passos.add(pergunta(pergunta, v));
        return v;
    }

    private static int lerInt(Deque<String> fila, List<String> passos, String pergunta) {
        String texto = ler(fila, passos, pergunta);
        try { return Integer.parseInt(texto); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Número inteiro inválido: " + texto); }
    }

    /** Rota prevista no chão, calculada a partir das ações reais da missão. */
    private static List<double[]> rota(Missao missao) {
        List<double[]> pts = new ArrayList<>();
        double x = 0, y = 0, h = 0;
        pts.add(new double[]{0, 0});
        for (AcaoDeVoo a : missao.getAcoes()) {
            int n = a.parametro().equals("-") ? 0 : Integer.parseInt(a.parametro().split(" ")[0]);
            if (a instanceof Avancar) {
                x += n * Math.cos(Math.toRadians(h));
                y += n * Math.sin(Math.toRadians(h));
                pts.add(new double[]{x, y});
            } else if (a instanceof GirarDireita) h += n;
        }
        return pts;
    }

    /* ---------------- comandos do kit do Tello, um por linha ---------------- */

    static String validarSdk(String c) {
        if (c.matches("command|takeoff|land|stop|battery\\?")) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(forward|back|left|right|up|down) (\\d{1,9})").matcher(c);
        if (m.matches()) { long n = Long.parseLong(m.group(2)); return n >= 20 && n <= 500 ? null : "a distância vai de 20 a 500 cm"; }
        m = java.util.regex.Pattern.compile("(cw|ccw) (\\d{1,9})").matcher(c);
        if (m.matches()) { long n = Long.parseLong(m.group(2)); return n >= 1 && n <= 360 ? null : "o giro vai de 1 a 360 graus"; }
        return "comando não suportado nesta página";
    }

    /** Tello simulado no nível dos comandos de texto. */
    static class TelloEmTexto {
        private final List<String> passos;
        private boolean conectado, voando;
        TelloEmTexto(List<String> passos) { this.passos = passos; }
        String enviar(String cmd) {
            String k = cmd.split(" ")[0];
            String r;
            if (k.equals("command")) { conectado = true; r = "ok"; }
            else if (!conectado) r = "error";
            else if (k.equals("battery?")) r = "87";
            else if (k.equals("takeoff")) { if (voando) r = "error"; else { voando = true; r = "ok"; } }
            else if (k.equals("land")) { if (!voando) r = "error"; else { voando = false; r = "ok"; } }
            else if (k.equals("stop")) r = "ok";
            else r = voando ? "ok" : "error";
            passos.add(mov(cmd, r));
            return r;
        }
    }

    static List<String> rodarSdk(List<String> linhas) {
        List<String> passos = new ArrayList<>();
        List<String> cmds = new ArrayList<>();
        for (String l : linhas) cmds.add(l.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim());
        List<String> erros = new ArrayList<>();
        for (int i = 0; i < cmds.size(); i++) {
            String e = validarSdk(cmds.get(i));
            if (e != null) erros.add("linha " + (i + 1) + ": " + cmds.get(i) + "  (" + e + ")");
        }
        if (!erros.isEmpty()) {
            erros.forEach(e -> passos.add(out("err", e)));
            passos.add(out("dica", "Nada foi enviado. Corrija as linhas acima."));
            passos.add(fim(null));
            return passos;
        }
        if (cmds.isEmpty() || !cmds.get(0).equals("command")) {
            cmds.add(0, "command");
            passos.add(out("dica", "Acrescentei \"command\" no começo, porque o Tello só aceita comandos depois dele."));
        }
        passos.add(plano(rotaSdk(cmds)));
        TelloEmTexto tello = new TelloEmTexto(passos);
        boolean voando = false, falhou = false;
        for (String c : cmds) {
            passos.add(out("in", "> " + c));
            String r = tello.enviar(c);
            boolean bom = r.matches("(?i)ok|\\d+");
            passos.add(out(bom ? "ok" : "err", "< " + r));
            if (!bom) { falhou = true; break; }
            if (c.equals("takeoff")) voando = true;
            if (c.equals("land")) voando = false;
        }
        if (falhou && voando) {
            passos.add(out("dica", "Tentando pousar por segurança..."));
            passos.add(out("in", "> land"));
            String r = tello.enviar("land");
            passos.add(out(r.equalsIgnoreCase("ok") ? "ok" : "err", "< " + r));
            if (r.equalsIgnoreCase("ok")) voando = false;
        }
        if (voando) passos.add(out("dica", "O drone ainda está no ar. O Tello pousa sozinho depois de 15 segundos sem comandos."));
        passos.add(fim(!falhou));
        return passos;
    }

    private static List<double[]> rotaSdk(List<String> cmds) {
        List<double[]> pts = new ArrayList<>();
        double x = 0, y = 0, h = 0;
        pts.add(new double[]{0, 0});
        for (String c : cmds) {
            String[] p = c.split(" ");
            if (p.length < 2) continue;
            double n = Double.parseDouble(p[1]);
            double dir = switch (p[0]) { case "forward" -> 0; case "back" -> 180; case "right" -> 90; case "left" -> -90; default -> Double.NaN; };
            if (!Double.isNaN(dir)) {
                x += n * Math.cos(Math.toRadians(h + dir));
                y += n * Math.sin(Math.toRadians(h + dir));
                pts.add(new double[]{x, y});
            } else if (p[0].equals("cw")) h += n;
            else if (p[0].equals("ccw")) h -= n;
        }
        return pts;
    }

    /* ---------------- testes automáticos do trabalho ---------------- */

    static List<String> rodarSuite() {
        List<String> passos = new ArrayList<>();
        passos.add(out(null, "Rodando a classe Testes do trabalho, com as classes Java de verdade:"));
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream antes = System.out;
        int passou = 0;
        String falha = null;
        try (PrintStream captura = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            System.setOut(captura);
            try { Testes.main(new String[0]); }
            catch (Throwable e) { falha = e.getMessage() != null ? e.getMessage() : e.toString(); }
        } finally {
            System.setOut(antes);
        }
        for (String linha : buffer.toString(StandardCharsets.UTF_8).split("\\R")) {
            if (linha.startsWith(">>> PASSOU")) { passou++; passos.add(out("ok", linha)); }
        }
        if (falha != null) passos.add(out("err", ">>> " + falha));
        passos.add(out(null, passou + " verificações passaram" + (falha == null ? "." : ", e uma falhou.")));
        passos.add(fim(falha == null));
        return passos;
    }

    /* ---------------- JSON mínimo ---------------- */

    static class Json {
        private final String s;
        private int i;
        Json(String s) { this.s = s; }
        Object ler() {
            Object v = valor();
            espaco();
            if (i != s.length()) throw erro("texto sobrando depois do JSON");
            return v;
        }
        private IllegalArgumentException erro(String m) { return new IllegalArgumentException("JSON inválido: " + m); }
        private void espaco() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
        private Object valor() {
            espaco();
            if (i >= s.length()) throw erro("fim inesperado");
            char c = s.charAt(i);
            if (c == '{') return objeto();
            if (c == '[') return lista();
            if (c == '"') return texto();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            int ini = i;
            while (i < s.length() && "+-.0123456789eE".indexOf(s.charAt(i)) >= 0) i++;
            if (ini == i) throw erro("caractere inesperado");
            try { return Double.parseDouble(s.substring(ini, i)); } catch (NumberFormatException e) { throw erro("número"); }
        }
        private Map<String, Object> objeto() {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            i++;
            espaco();
            if (s.charAt(i) == '}') { i++; return m; }
            while (true) {
                espaco();
                String k = texto();
                espaco();
                if (i >= s.length() || s.charAt(i++) != ':') throw erro("faltou :");
                m.put(k, valor());
                espaco();
                if (i >= s.length()) throw erro("fim inesperado");
                char c = s.charAt(i++);
                if (c == '}') return m;
                if (c != ',') throw erro("faltou ,");
            }
        }
        private List<Object> lista() {
            List<Object> l = new ArrayList<>();
            i++;
            espaco();
            if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
            while (true) {
                l.add(valor());
                espaco();
                if (i >= s.length()) throw erro("fim inesperado");
                char c = s.charAt(i++);
                if (c == ']') return l;
                if (c != ',') throw erro("faltou ,");
            }
        }
        private String texto() {
            if (i >= s.length() || s.charAt(i) != '"') throw erro("esperava texto");
            i++;
            StringBuilder b = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return b.toString();
                if (c == '\\') {
                    if (i >= s.length()) break;
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n' -> b.append('\n');
                        case 't' -> b.append('\t');
                        case 'r' -> b.append('\r');
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'u' -> {
                            if (i + 4 > s.length()) throw erro("escape \\u");
                            try { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); } catch (NumberFormatException x) { throw erro("escape \\u"); }
                            i += 4;
                        }
                        default -> b.append(e);
                    }
                } else b.append(c);
            }
            throw erro("texto sem fim");
        }
    }
}
