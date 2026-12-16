package missaotello;

import java.util.Arrays;
import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/**
 * Painel que desenha o voo visto de cima: grade em centímetros, base, rota planejada,
 * caminho percorrido, área delimitada, o drone e, ao lado, a altura.
 * Os métodos públicos podem ser chamados de qualquer thread: a mudança é levada para a
 * thread da interface antes de redesenhar.
 */
public class PainelVoo extends JPanel {
    private static final Color FUNDO = new Color(0xF4F8FB);
    private static final Color GRADE = new Color(0xDCE7F0);
    private static final Color GRADE_FORTE = new Color(0xB9CFDF);
    private static final Color TEXTO = new Color(0x5A7088);
    private static final Color TINTA = new Color(0x102A43);
    private static final Color AZUL = new Color(0x0B8FB5);
    private static final Color PLANO = new Color(0x7FA7BF);
    private static final Color AREA = new Color(31, 182, 160, 60);
    private static final Color VERMELHO = new Color(0xC0322B);
    private static final int LARGURA_ALTURA = 92;
    private static final double ALTURA_MAXIMA = 150;

    private final List<double[]> plano = new ArrayList<>();
    private final List<double[]> rota = new ArrayList<>();
    private EstadoVoo estado = EstadoVoo.NO_SOLO;
    private double[] falha;
    private String aviso = "";

    public PainelVoo() {
        setBackground(FUNDO);
        setPreferredSize(new Dimension(760, 520));
        prepararPlano(Arrays.asList(new double[]{0, 0}, new double[]{100, 0}, new double[]{100, 60}, new double[]{0, 60}, new double[]{0, 0}));
    }

    /** Começa uma missão nova: guarda a rota planejada e apaga o caminho anterior. */
    public void prepararPlano(List<double[]> pontos) {
        naInterface(() -> {
            plano.clear();
            plano.addAll(pontos);
            rota.clear();
            rota.add(new double[]{0, 0});
            estado = EstadoVoo.NO_SOLO;
            falha = null;
            aviso = "";
        });
    }

    public void mostrar(EstadoVoo novo) { naInterface(() -> estado = novo); }

    public void adicionarPonto(double x, double y) { naInterface(() -> rota.add(new double[]{x, y})); }

    public void marcarFalha() { naInterface(() -> falha = new double[]{estado.x(), estado.y()}); }

    public void definirAviso(String texto) { naInterface(() -> aviso = texto == null ? "" : texto); }

    /** Estado mostrado agora. Chamar na thread da interface. */
    public EstadoVoo getEstado() { return estado; }

    /** Soma dos trechos percorridos, incluindo o trecho em andamento. Chamar na thread da interface. */
    public double distanciaPercorrida() {
        double total = 0;
        for (int i = 1; i < rota.size(); i++) {
            double[] a = rota.get(i - 1), b = rota.get(i);
            total += Math.hypot(b[0] - a[0], b[1] - a[1]);
        }
        double[] ultimo = rota.get(rota.size() - 1);
        if (estado.voando()) total += Math.hypot(estado.x() - ultimo[0], estado.y() - ultimo[1]);
        return total;
    }

    /** Área do polígono percorrido, pela fórmula do laço, ou zero se o caminho não fechou na base. */
    public double areaPercorrida() {
        if (rota.size() < 4 || falha != null) return 0;
        double[] a = rota.get(0), b = rota.get(rota.size() - 1);
        if (Math.hypot(a[0] - b[0], a[1] - b[1]) > 1) return 0;
        double soma = 0;
        for (int i = 0; i < rota.size() - 1; i++) {
            double[] p = rota.get(i), q = rota.get(i + 1);
            soma += p[0] * q[1] - q[0] * p[1];
        }
        return Math.abs(soma) / 2;
    }

    private void naInterface(Runnable r) {
        if (SwingUtilities.isEventDispatchThread()) { r.run(); repaint(); }
        else SwingUtilities.invokeLater(() -> { r.run(); repaint(); });
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        int largura = getWidth() - LARGURA_ALTURA, altura = getHeight();
        Escala e = calcularEscala(largura, altura);
        desenharGrade(g, e, largura, altura);
        desenharBase(g, e);
        desenharPlano(g, e);
        desenharArea(g, e);
        desenharRota(g, e);
        if (falha != null) desenharFalha(g, e);
        desenharDrone(g, e);
        desenharAltura(g, largura, altura);
        desenharLegenda(g, e);
        g.dispose();
    }

    /** Converte centímetros do voo em pixels da tela. */
    private static final class Escala {
        private final double s, ox, oy;
        private final int passo;
        Escala(double s, double ox, double oy, int passo) { this.s = s; this.ox = ox; this.oy = oy; this.passo = passo; }
        double s() { return s; }
        double ox() { return ox; }
        double oy() { return oy; }
        int passo() { return passo; }
        double px(double x) { return ox + x * s; }
        double py(double y) { return oy + y * s; }
    }

    private Escala calcularEscala(int largura, int altura) {
        double minX = 0, maxX = 0, minY = 0, maxY = 0;
        List<double[]> todos = new ArrayList<>(plano);
        todos.addAll(rota);
        todos.add(new double[]{estado.x(), estado.y()});
        for (double[] p : todos) {
            minX = Math.min(minX, p[0]); maxX = Math.max(maxX, p[0]);
            minY = Math.min(minY, p[1]); maxY = Math.max(maxY, p[1]);
        }
        double vaoX = Math.max(maxX - minX, 120), vaoY = Math.max(maxY - minY, 80);
        double margem = 70;
        double s = Math.min((largura - 2 * margem) / vaoX, (altura - 2 * margem) / vaoY);
        double ox = (largura - (maxX - minX) * s) / 2 - minX * s;
        double oy = (altura - (maxY - minY) * s) / 2 - minY * s;
        int passo = 10;
        for (int p : new int[]{10, 20, 25, 50, 100, 200}) { passo = p; if (p * s >= 38) break; }
        return new Escala(s, ox, oy, passo);
    }

    private void desenharGrade(Graphics2D g, Escala e, int largura, int altura) {
        g.setFont(getFont().deriveFont(10f));
        int inicioX = (int) Math.floor(-e.ox() / e.s() / e.passo()) - 1;
        int fimX = (int) Math.ceil((largura - e.ox()) / e.s() / e.passo()) + 1;
        int inicioY = (int) Math.floor(-e.oy() / e.s() / e.passo()) - 1;
        int fimY = (int) Math.ceil((altura - e.oy()) / e.s() / e.passo()) + 1;
        for (int i = inicioX; i <= fimX; i++) {
            double x = e.px(i * e.passo());
            g.setColor(i % 5 == 0 ? GRADE_FORTE : GRADE);
            g.draw(new Line2D.Double(x, 0, x, altura));
            if (i % 2 == 0 && i != 0) { g.setColor(TEXTO); g.drawString(String.valueOf(i * e.passo()), (float) x + 3, altura - 8); }
        }
        for (int j = inicioY; j <= fimY; j++) {
            double y = e.py(j * e.passo());
            g.setColor(j % 5 == 0 ? GRADE_FORTE : GRADE);
            g.draw(new Line2D.Double(0, y, largura, y));
            if (j % 2 == 0 && j != 0) { g.setColor(TEXTO); g.drawString(String.valueOf(j * e.passo()), 6, (float) y - 3); }
        }
    }

    private void desenharBase(Graphics2D g, Escala e) {
        double x = e.px(0), y = e.py(0), r = 22;
        g.setColor(new Color(0xDFF2F9));
        g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
        g.setColor(AZUL);
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
        g.setFont(getFont().deriveFont(Font.BOLD, 11f));
        g.drawString("BASE", (float) (x - 15), (float) (y - r - 8));
    }

    private void desenharPlano(Graphics2D g, Escala e) {
        if (plano.size() < 2) return;
        g.setColor(PLANO);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{9f, 7f}, 0f));
        g.draw(caminho(plano, e, null));
        g.setFont(getFont().deriveFont(11f));
        for (int i = 1; i < plano.size(); i++) {
            double[] a = plano.get(i - 1), b = plano.get(i);
            double lado = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (lado < 1) continue;
            double mx = e.px((a[0] + b[0]) / 2), my = e.py((a[1] + b[1]) / 2);
            double nx = -(b[1] - a[1]) / lado, ny = (b[0] - a[0]) / lado;
            String t = Math.round(lado) + " cm";
            FontMetrics fm = g.getFontMetrics();
            double tx = mx - nx * 22 - fm.stringWidth(t) / 2.0, ty = my - ny * 22 + 4;
            g.setColor(new Color(255, 255, 255, 220));
            g.fill(new RoundRectangle2D.Double(tx - 6, ty - 13, fm.stringWidth(t) + 12, 18, 18, 18));
            g.setColor(TEXTO);
            g.drawString(t, (float) tx, (float) ty);
        }
    }

    private void desenharArea(Graphics2D g, Escala e) {
        double area = areaPercorrida();
        if (area <= 0) return;
        g.setColor(AREA);
        g.fill(caminho(rota, e, null));
        double cx = 0, cy = 0;
        for (double[] p : rota) { cx += p[0]; cy += p[1]; }
        cx /= rota.size(); cy /= rota.size();
        String t = String.format("Área percorrida: %,.0f cm²", area).replace(',', '.');
        g.setFont(getFont().deriveFont(Font.BOLD, 13f));
        FontMetrics fm = g.getFontMetrics();
        double x = e.px(cx) - fm.stringWidth(t) / 2.0, y = e.py(cy) + 5;
        g.setColor(new Color(230, 250, 244, 235));
        g.fill(new RoundRectangle2D.Double(x - 10, y - 17, fm.stringWidth(t) + 20, 25, 25, 25));
        g.setColor(new Color(0x086A56));
        g.drawString(t, (float) x, (float) y);
    }

    private void desenharRota(Graphics2D g, Escala e) {
        g.setColor(AZUL);
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double[] atual = estado.voando() ? new double[]{estado.x(), estado.y()} : null;
        if (rota.size() > 1 || atual != null) g.draw(caminho(rota, e, atual));
    }

    private void desenharFalha(Graphics2D g, Escala e) {
        double x = e.px(falha[0]), y = e.py(falha[1]);
        g.setColor(VERMELHO);
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(x - 16, y - 16, 32, 32));
        g.draw(new Line2D.Double(x - 8, y - 8, x + 8, y + 8));
        g.draw(new Line2D.Double(x + 8, y - 8, x - 8, y + 8));
        g.setFont(getFont().deriveFont(Font.BOLD, 12f));
        g.drawString("sem resposta", (float) x + 22, (float) y + 5);
    }

    private void desenharDrone(Graphics2D g, Escala e) {
        double x = e.px(estado.x()), y = e.py(estado.y());
        double tamanho = 1 + Math.min(estado.altura(), ALTURA_MAXIMA) / 400;
        // sombra no chão, mais clara quanto mais alto
        int alfa = estado.altura() > 1 ? 50 : 80;
        g.setColor(new Color(16, 42, 67, alfa));
        g.fill(new Ellipse2D.Double(x - 20, y - 9 + estado.altura() * 0.08, 40, 18));

        AffineTransform antes = g.getTransform();
        g.translate(x, y - estado.altura() * 0.08);
        g.rotate(Math.toRadians(estado.direcao()));
        g.scale(tamanho, tamanho);
        Color helice = estado.voando() ? new Color(11, 143, 181, 90) : new Color(120, 140, 160, 60);
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int sx : new int[]{-1, 1}) for (int sy : new int[]{-1, 1}) {
            g.setColor(new Color(0x24425A));
            g.draw(new Line2D.Double(0, 0, sx * 14, sy * 14));
            g.setColor(helice);
            g.fill(new Ellipse2D.Double(sx * 14 - 9, sy * 14 - 9, 18, 18));
            g.setColor(new Color(0x24425A));
            g.setStroke(new BasicStroke(1.6f));
            g.draw(new Ellipse2D.Double(sx * 14 - 9, sy * 14 - 9, 18, 18));
            g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        }
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Double(-11, -8, 22, 16, 7, 7));
        g.setColor(TINTA);
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new RoundRectangle2D.Double(-11, -8, 22, 16, 7, 7));
        g.setColor(AZUL);
        Path2D frente = new Path2D.Double();
        frente.moveTo(15, 0); frente.lineTo(7, -5); frente.lineTo(7, 5); frente.closePath();
        g.fill(frente);
        g.setTransform(antes);
    }

    private void desenharAltura(Graphics2D g, int x0, int altura) {
        int topo = 40, base = altura - 40, cx = x0 + LARGURA_ALTURA / 2;
        g.setColor(Color.WHITE);
        g.fillRect(x0, 0, LARGURA_ALTURA, altura);
        g.setColor(GRADE_FORTE);
        g.drawLine(x0, 0, x0, altura);
        g.setColor(GRADE);
        g.fill(new RoundRectangle2D.Double(cx - 6, topo, 12, base - topo, 12, 12));
        double h = Math.max(0, Math.min(estado.altura(), ALTURA_MAXIMA));
        double y = base - (base - topo) * h / ALTURA_MAXIMA;
        g.setColor(AZUL);
        g.fill(new RoundRectangle2D.Double(cx - 6, y, 12, base - y, 12, 12));
        g.fill(new Ellipse2D.Double(cx - 9, y - 9, 18, 18));
        g.setColor(TEXTO);
        g.setFont(getFont().deriveFont(Font.BOLD, 11f));
        centralizar(g, "ALTURA", cx, 24);
        g.setFont(getFont().deriveFont(10f));
        centralizar(g, (int) ALTURA_MAXIMA + " cm", cx, topo - 6);
        centralizar(g, "0 cm", cx, base + 16);
        g.setColor(TINTA);
        g.setFont(getFont().deriveFont(Font.BOLD, 13f));
        centralizar(g, Math.round(estado.altura()) + " cm", cx, altura - 8);
    }

    private void desenharLegenda(Graphics2D g, Escala e) {
        g.setFont(getFont().deriveFont(11f));
        String legenda = "Visão de cima · cada quadrado tem " + e.passo() + " cm";
        g.setColor(new Color(255, 255, 255, 230));
        g.fill(new RoundRectangle2D.Double(6, 6, g.getFontMetrics().stringWidth(legenda) + 14, 20, 10, 10));
        g.setColor(TEXTO);
        g.drawString(legenda, 13, 20);
        if (!aviso.isEmpty()) {
            g.setFont(getFont().deriveFont(Font.BOLD, 13f));
            FontMetrics fm = g.getFontMetrics();
            int w = fm.stringWidth(aviso) + 28, x = (getWidth() - LARGURA_ALTURA - w) / 2;
            g.setColor(new Color(255, 255, 255, 235));
            g.fill(new RoundRectangle2D.Double(x, 10, w, 30, 30, 30));
            g.setColor(TINTA);
            g.drawString(aviso, x + 14, 30);
        }
    }

    private static void centralizar(Graphics2D g, String t, int cx, int y) {
        g.drawString(t, cx - g.getFontMetrics().stringWidth(t) / 2, y);
    }

    private static Path2D caminho(List<double[]> pontos, Escala e, double[] extra) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < pontos.size(); i++) {
            double[] q = pontos.get(i);
            if (i == 0) p.moveTo(e.px(q[0]), e.py(q[1])); else p.lineTo(e.px(q[0]), e.py(q[1]));
        }
        if (extra != null) p.lineTo(e.px(extra[0]), e.py(extra[1]));
        return p;
    }
}
