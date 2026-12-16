package missaotello;

import java.util.Arrays;
import java.io.UnsupportedEncodingException;
import java.util.Collections;
import java.nio.file.Paths;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;

/**
 * Janela principal do projeto no NetBeans. Usa as mesmas classes da versão de terminal:
 * Missao monta e executa o retângulo, DroneSimulado e DroneTello são os drones,
 * RelatorioNaTela herda de RelatorioMissao e DroneNaTela envolve o drone escolhido
 * para desenhar cada movimento no PainelVoo. O drone é escolhido uma vez, pelo modo.
 */
public class TelaMissao extends JFrame {
    private static final Color AZUL = new Color(0x0B8FB5);
    private static final Color VERDE = new Color(0x0F7A58), VERDE_CLARO = new Color(0xE3F6EE);
    private static final Color LARANJA = new Color(0xA85F00), LARANJA_CLARO = new Color(0xFFF4E0);
    private static final Color VERMELHO = new Color(0xC0322B), VERMELHO_CLARO = new Color(0xFDECEB);
    private static final Color CINZA = new Color(0x5A7088), CINZA_CLARO = new Color(0xEEF3F7);
    private static final Color INFO = new Color(0x096F8E), INFO_CLARO = new Color(0xE3F4FA);

    private final PainelVoo painel = new PainelVoo();
    private final JTextArea log = new JTextArea();
    private final JLabel resultado = new JLabel();

    private final JComboBox<String> modo = new JComboBox<>(new String[]{"1 · Simulado", "2 · Tello real"});
    private final JSpinner bateria = numero(80, 0, 100);
    private final JSpinner avancoSemResposta = numero(0, 0, 4);
    private final JSpinner ladoMaximo = numero(150, 20, 500);
    private final JSpinner pausa = new JSpinner(new SpinnerNumberModel(DroneTello.PAUSA_PADRAO_MS / 1000, 1,
            DroneTello.PAUSA_MAXIMA_MS / 1000, 1));
    private final JSpinner comprimento = numero(100, 0, 5000);
    private final JSpinner largura = numero(60, 0, 5000);
    private final JSpinner distanciaManual = numero(50, 20, 500);
    private final JComboBox<String> velocidade = new JComboBox<>(new String[]{"Lenta", "Normal", "Rápida", "Instantânea"});

    private final JLabel stModo = valor(), stEstado = valor(), stBateria = valor(), stAltura = valor(),
            stPosicao = valor(), stDirecao = valor(), stDistancia = valor();
    private final List<JComponent> botoes = new ArrayList<>();
    private final JButton pousarAgora = new JButton("■ Pousar agora");

    private RelatorioNaTela ultimoRelatorio;
    private volatile Drone droneEmMissao;
    private volatile Missao missaoEmExecucao;
    private boolean fecharAoTerminar, manualOcupado;
    private Drone droneManual;
    private DroneNaTela droneManualNaTela;
    private boolean manualReal;
    private RelatorioNaTela relatorioManual;
    private Integer ultimaBateria;

    public TelaMissao() {
        super("Missão de inspeção com o drone Tello · POO");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 720));
        setSize(1360, 860);
        setLocationRelativeTo(null);
        setExtendedState(MAXIMIZED_BOTH);

        JPanel raiz = new JPanel(new BorderLayout());
        raiz.add(cabecalho(), BorderLayout.NORTH);
        raiz.add(centro(), BorderLayout.CENTER);
        raiz.add(controles(), BorderLayout.EAST);
        setContentPane(raiz);

        modo.addActionListener(e -> atualizarModo());
        atualizarModo();
        mostrarResultado(CINZA, CINZA_CLARO, "Pronto. Escolha um teste à direita ou ajuste os valores e clique em Executar missão.");
        new Timer(80, e -> atualizarStatus()).start();
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { fechar(); }
        });
    }

    // ------------------------------------------------------------ montagem da tela

    private JComponent cabecalho() {
        JPanel topo = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0;
                g.setPaint(new GradientPaint(0, 0, new Color(0x0C2740), getWidth(), 0, new Color(0x0B7AA0)));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        topo.setBorder(new EmptyBorder(10, 16, 10, 16));
        JLabel titulo = new JLabel("<html><span style='font-size:15pt;font-weight:bold;color:white'>Missão de inspeção com o drone Tello</span>"
                + "<br><span style='color:#bcd8ea'>Programação Orientada a Objetos · Vitor Brito Carvalho</span></html>");
        topo.add(titulo, BorderLayout.WEST);

        JPanel status = new JPanel(new GridLayout(1, 7, 8, 0));
        status.setOpaque(false);
        status.add(chip("Modo", stModo));
        status.add(chip("Estado", stEstado));
        status.add(chip("Bateria", stBateria));
        status.add(chip("Altura", stAltura));
        status.add(chip("Posição", stPosicao));
        status.add(chip("Direção", stDirecao));
        status.add(chip("Distância", stDistancia));
        topo.add(status, BorderLayout.EAST);
        return topo;
    }

    private JComponent centro() {
        JPanel centro = new JPanel(new BorderLayout());
        resultado.setOpaque(true);
        resultado.setBorder(new EmptyBorder(10, 16, 10, 16));
        resultado.setFont(resultado.getFont().deriveFont(Font.BOLD, 14f));

        JPanel cima = new JPanel(new BorderLayout());
        cima.add(painel, BorderLayout.CENTER);
        cima.add(resultado, BorderLayout.SOUTH);

        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        log.setBackground(new Color(0x0E1D2B));
        log.setForeground(new Color(0xD6E8F4));
        log.setCaretColor(Color.WHITE);
        log.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane rolagem = new JScrollPane(log);
        rolagem.setBorder(BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(), "Relatório e saída do programa"));
        rolagem.setPreferredSize(new Dimension(100, 190));

        JSplitPane divisao = new JSplitPane(JSplitPane.VERTICAL_SPLIT, cima, rolagem);
        divisao.setResizeWeight(0.78);
        divisao.setBorder(null);
        centro.add(divisao, BorderLayout.CENTER);
        return centro;
    }

    private JComponent controles() {
        JPanel coluna = new JPanel();
        coluna.setLayout(new BoxLayout(coluna, BoxLayout.Y_AXIS));
        coluna.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel missao = secao("Missão do enunciado");
        missao.add(linha("Modo", modo));
        missao.add(linha("Bateria simulada (%)", bateria));
        missao.add(linha("Avanço sem resposta", avancoSemResposta));
        missao.add(linha("Lado máximo, modo real (cm)", ladoMaximo));
        missao.add(linha("Pausa após movimento, real (s)", pausa));
        missao.add(linha("Comprimento (cm)", comprimento));
        missao.add(linha("Largura (cm)", largura));
        missao.add(par(botao("Ver sequência", e -> verSequencia()), botao("▶ Executar missão", e -> executarMissao(true, null, null))));
        pousarAgora.setForeground(VERMELHO);
        pousarAgora.setMargin(new Insets(6, 6, 6, 6));
        pousarAgora.setToolTipText("Durante a missão: o drone termina o movimento em andamento e pousa.");
        pousarAgora.setEnabled(false);
        pousarAgora.addActionListener(e -> pousarAgora());
        missao.add(inteiro(pousarAgora));
        coluna.add(missao);

        JPanel testes = secao("Testes do enunciado");
        testes.add(inteiro(botao("Teste 1 · missão válida, 100 por 60 cm", e -> teste("Teste 1", 1, 80, 0, 500, 100, 60, "sucesso"))));
        testes.add(inteiro(botao("Teste 2 · distância inválida, lado de 10 cm", e -> teste("Teste 2", 1, 80, 0, 500, 100, 10, "recusa-medida"))));
        testes.add(inteiro(botao("Teste 3 · bateria com 29%", e -> teste("Teste 3", 1, 29, 0, 500, 100, 60, "recusa-bateria"))));
        testes.add(inteiro(botao("Teste 4 · bateria com 30%", e -> teste("Teste 4", 1, 30, 0, 500, 100, 60, "sucesso"))));
        testes.add(inteiro(botao("Teste 5 · falha no segundo avanço", e -> teste("Teste 5", 1, 80, 2, 500, 100, 60, "falha-tratada"))));
        testes.add(inteiro(botao("Teste 6 · classe Testes, com Tello falso por UDP", e -> rodarClasseTestes())));
        testes.add(inteiro(botao("Teste 7 · lado acima do máximo do modo real", e -> teste("Teste 7", 2, 80, 0, 150, 200, 60, "recusa-medida"))));
        coluna.add(testes);

        JPanel manual = secao("Controle manual com as ações do trabalho");
        manual.add(par(botao("Conectar", e -> conectarManual()), botao("Bateria", e -> manual("bateria"))));
        manual.add(par(botao("Decolar", e -> manual("decolar")), botao("Pousar", e -> manual("pousar"))));
        manual.add(linha("Distância do avanço (cm)", distanciaManual));
        manual.add(par(botao("Avançar", e -> manual("avancar")), botao("Girar 90° à direita", e -> manual("girar"))));
        coluna.add(manual);

        JPanel outros = secao("Tela e relatório");
        outros.add(linha("Velocidade da animação", velocidade));
        velocidade.setSelectedIndex(1);
        outros.add(par(botao("Salvar relatório CSV", e -> salvarRelatorio()), botao("Limpar", e -> limpar())));
        coluna.add(outros);
        coluna.add(Box.createVerticalGlue());

        JScrollPane rolagem = new JScrollPane(coluna, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        rolagem.setPreferredSize(new Dimension(420, 100));
        rolagem.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, new Color(0xD3E0EC)));
        rolagem.getVerticalScrollBar().setUnitIncrement(16);
        return rolagem;
    }

    private static JPanel secao(String titulo) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        TitledBorder borda = BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(0xD3E0EC)), titulo);
        borda.setTitleFont(borda.getTitleFont() == null ? new Font(Font.SANS_SERIF, Font.BOLD, 12) : borda.getTitleFont().deriveFont(Font.BOLD));
        borda.setTitleColor(new Color(0x096F8E));
        p.setBorder(BorderFactory.createCompoundBorder(borda, new EmptyBorder(4, 6, 6, 6)));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return p;
    }

    private static JComponent linha(String rotulo, JComponent campo) {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setBorder(new EmptyBorder(3, 0, 3, 0));
        p.add(new JLabel(rotulo), BorderLayout.CENTER);
        campo.setPreferredSize(new Dimension(118, campo.getPreferredSize().height));
        p.add(campo, BorderLayout.EAST);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return p;
    }

    private static JComponent inteiro(JComponent a) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(new EmptyBorder(3, 0, 3, 0));
        p.add(a, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return p;
    }

    private static JComponent par(JComponent a, JComponent b) {
        JPanel p = new JPanel(new GridLayout(1, 2, 6, 0));
        p.setBorder(new EmptyBorder(3, 0, 3, 0));
        p.add(a);
        p.add(b == null ? new JLabel() : b);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return p;
    }

    private JButton botao(String texto, java.awt.event.ActionListener acao) {
        JButton b = new JButton(texto);
        b.setMargin(new Insets(6, 6, 6, 6));
        b.addActionListener(acao);
        botoes.add(b);
        return b;
    }

    private static JSpinner numero(int inicial, int minimo, int maximo) {
        return new JSpinner(new SpinnerNumberModel(inicial, minimo, maximo, 10));
    }

    private static JLabel valor() {
        JLabel l = new JLabel("-");
        l.setForeground(Color.WHITE);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 13f));
        return l;
    }

    private static JComponent chip(String nome, JLabel valor) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel n = new JLabel(nome.toUpperCase());
        n.setForeground(new Color(0xBCD8EA));
        n.setFont(n.getFont().deriveFont(10f));
        p.add(n, BorderLayout.NORTH);
        p.add(valor, BorderLayout.CENTER);
        return p;
    }

    // ------------------------------------------------------------ estado na tela

    private void atualizarModo() {
        boolean real = modo.getSelectedIndex() == 1;
        ladoMaximo.setEnabled(real);
        pausa.setEnabled(real);
        bateria.setEnabled(!real);
        avancoSemResposta.setEnabled(!real);
    }

    private void atualizarStatus() {
        EstadoVoo e = painel.getEstado();
        stModo.setText(modo.getSelectedIndex() == 1 ? "Tello real" : "Simulado");
        stEstado.setText(e.voando() ? (e.altura() < 79 ? "Subindo" : "Voando") : "No solo");
        stBateria.setText(ultimaBateria == null ? "-" : ultimaBateria + "%");
        stAltura.setText(Math.round(e.altura()) + " cm");
        stPosicao.setText("(" + Math.round(e.x()) + ", " + Math.round(e.y()) + ")");
        stDirecao.setText(Math.round(((e.direcao() % 360) + 360) % 360) + "°");
        stDistancia.setText(Math.round(painel.distanciaPercorrida()) + " cm");
    }

    private void ocupado(boolean sim) {
        for (JComponent b : botoes) b.setEnabled(!sim);
        modo.setEnabled(!sim);
        setCursor(sim ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    private void logar(String texto) {
        SwingUtilities.invokeLater(() -> {
            log.append(texto + "\n");
            log.setCaretPosition(log.getDocument().getLength());
        });
    }

    private void mostrarResultado(Color texto, Color fundo, String mensagem) {
        resultado.setForeground(texto);
        resultado.setBackground(fundo);
        resultado.setText("<html>" + mensagem.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
        resultado.putClientProperty("texto", mensagem);
    }

    private int pausaMs() { return (int) pausa.getValue() * 1000; }

    /**
     * Mensagens do DroneTello: cada comando enviado, a resposta e quanto tempo levou.
     * Vão para o log, e o comando que está esperando resposta aparece na faixa de resultado.
     */
    private void avisoDoTello(String texto) {
        logar("   " + texto);
        if (texto.startsWith("-> ")) {
            String resumo = "Tello: " + texto.replaceAll("\\s+", " ").trim();
            SwingUtilities.invokeLater(() -> mostrarResultado(INFO, INFO_CLARO, resumo));
        }
    }

    private String textoDoTempoEstimado(Missao missao) {
        return "Tempo estimado no Tello real: cerca de " + DroneTello.segundos(missao.tempoEstimadoNoTelloMs(pausaMs()))
                + ". Cada comando espera o ok do drone, e cada movimento tem uma pausa de "
                + DroneTello.segundos(pausaMs()) + " antes do próximo.";
    }

    private double fatorVelocidade() {
        switch (velocidade.getSelectedIndex()) {
            case 0: return 0.5;
            case 2: return 2.5;
            case 3: return 0;
            default: return 1;
        }
    }

    // ------------------------------------------------------------ missão

    private Missao montarMissao(RelatorioNaTela relatorio) {
        int maximo = modo.getSelectedIndex() == 1 ? (int) ladoMaximo.getValue() : 500;
        try {
            return Missao.retangulo((int) comprimento.getValue(), (int) largura.getValue(), maximo);
        } catch (IllegalArgumentException e) {
            relatorio.registrar("Validacao", "-", "RECUSADA: " + e.getMessage());
            return null;
        }
    }

    private void verSequencia() {
        logar("");
        RelatorioNaTela relatorio = new RelatorioNaTela(this::logar);
        Missao missao = montarMissao(relatorio);
        if (missao == null) { mostrarResultado(LARANJA, LARANJA_CLARO, "Medida inválida: veja o relatório abaixo."); return; }
        logar("Sequência planejada:");
        for (AcaoDeVoo acao : missao.getAcoes()) logar("  " + acao);
        logar(textoDoTempoEstimado(missao));
        painel.prepararPlano(rotaPlanejada(missao));
    }

    private void teste(String nome, int modoTeste, int bat, int falha, int maximo, int comp, int larg, String esperado) {
        modo.setSelectedIndex(modoTeste - 1);
        bateria.setValue(bat);
        avancoSemResposta.setValue(falha);
        ladoMaximo.setValue(maximo);
        comprimento.setValue(comp);
        largura.setValue(larg);
        executarMissao(false, nome, esperado);
    }

    /**
     * Mesmo fluxo do Main: valida, mostra a sequência, pede confirmação, escolhe o drone uma vez
     * e executa. Os testes confirmam sozinhos, como o "s" nas linhas do documento de testes.
     */
    private void executarMissao(boolean pedirConfirmacao, String nomeTeste, String esperado) {
        boolean real = modo.getSelectedIndex() == 1;
        logar("");
        logar("=== " + (nomeTeste != null ? nomeTeste : "Missão") + (real ? " · Tello real" : " · drone simulado") + " ===");
        RelatorioNaTela relatorio = new RelatorioNaTela(this::logar);
        ultimoRelatorio = relatorio;
        ultimaBateria = null;

        Missao missao = montarMissao(relatorio);
        if (missao == null) { painel.prepararPlano(Collections.<double[]>emptyList()); concluir(relatorio, false, nomeTeste, esperado); return; }
        logar("Sequência planejada:");
        for (AcaoDeVoo acao : missao.getAcoes()) logar("  " + acao);
        logar(textoDoTempoEstimado(missao));
        painel.prepararPlano(rotaPlanejada(missao));

        if (pedirConfirmacao || real) {
            String aviso = real ? "\n\nDRONE REAL: computador no Wi-Fi TELLO, área livre, drone sobre piso plano e iluminado,"
                    + " com supervisão.\nTempo estimado: cerca de " + DroneTello.segundos(missao.tempoEstimadoNoTelloMs(pausaMs()))
                    + ". O programa espera o ok de cada comando e faz pausa de " + DroneTello.segundos(pausaMs())
                    + " depois de cada movimento." : "";
            int resposta = JOptionPane.showConfirmDialog(this, "Confirmar decolagem?\nRetângulo de " + comprimento.getValue()
                    + " por " + largura.getValue() + " cm." + aviso, "Confirmar decolagem", JOptionPane.YES_NO_OPTION,
                    real ? JOptionPane.WARNING_MESSAGE : JOptionPane.QUESTION_MESSAGE);
            if (resposta != JOptionPane.YES_OPTION) {
                relatorio.registrar("Missao", "-", "CANCELADA pelo operador");
                concluir(relatorio, false, nomeTeste, esperado);
                return;
            }
        }

        if (droneManual != null) {
            logar("Controle manual desconectado para a missão usar o drone.");
            fecharDroneManual(); // se o drone do controle manual puder estar no ar, ele manda land
        }
        Drone drone;
        try {
            drone = real ? new DroneTello(pausaMs(), this::avisoDoTello)
                         : new DroneSimulado((int) bateria.getValue(), (int) avancoSemResposta.getValue());
        } catch (IllegalArgumentException e) {
            relatorio.registrar("Validacao", "-", "RECUSADA: " + e.getMessage());
            concluir(relatorio, false, nomeTeste, esperado);
            return;
        }
        // No modo real o drone já levou o tempo de verdade; o desenho só acompanha, rápido.
        DroneNaTela naTela = new DroneNaTela(drone, painel, real ? () -> 4.0 : this::fatorVelocidade, b -> ultimaBateria = b);
        droneEmMissao = naTela;
        missaoEmExecucao = missao;
        ocupado(true);
        pousarAgora.setEnabled(true);
        mostrarResultado(INFO, INFO_CLARO, real ? "Conectando ao Tello…" : "Executando a missão…");
        new SwingWorker<Boolean, Void>() {
            @Override protected Boolean doInBackground() { return missao.executar(naTela, relatorio); }
            @Override protected void done() {
                naTela.close();
                droneEmMissao = null;
                missaoEmExecucao = null;
                pousarAgora.setEnabled(false);
                boolean ok;
                try { ok = get(); } catch (Exception e) { ok = false; logar("Erro inesperado: " + e.getMessage()); }
                logar(ok ? "Missão concluída." : "Missão não concluída.");
                salvarAutomatico(relatorio);
                concluir(relatorio, ok, nomeTeste, esperado);
                ocupado(false);
                if (fecharAoTerminar) encerrar();
            }
        }.execute();
    }

    /** Diz em português o que aconteceu e, nos testes, se o resultado é o que o enunciado pede. */
    private void concluir(RelatorioNaTela r, boolean ok, String nomeTeste, String esperado) {
        String categoria, texto;
        Color cor, fundo;
        String falha = r.linhaCom(";NAO CONFIRMADA");
        String erro = r.linhaCom(";ERRO: ");
        String preparacao = r.linhaCom(";Preparacao;-;FALHA: ");
        if (r.contem(";Validacao;")) {
            categoria = "recusa-medida"; cor = LARANJA; fundo = LARANJA_CLARO;
            texto = "Recusada na validação: " + resultadoDa(r.linhaCom(";Validacao;")).replace("RECUSADA: ", "")
                    + ". O drone não decolou.";
        } else if (r.contem("CANCELADA")) {
            categoria = "cancelada"; cor = LARANJA; fundo = LARANJA_CLARO;
            texto = "Missão cancelada pelo operador. Nenhum comando de voo foi enviado.";
        } else if (r.contem("RECUSADA: bateria")) {
            categoria = "recusa-bateria"; cor = LARANJA; fundo = LARANJA_CLARO;
            texto = "Missão recusada pela bateria, abaixo de " + Missao.BATERIA_MINIMA + "%. O drone não decolou.";
        } else if (r.contem("INTERROMPIDA")) {
            categoria = "interrompida"; cor = LARANJA; fundo = LARANJA_CLARO;
            texto = "Missão interrompida pelo operador." + (r.contem("PousoDeEmergencia") ? " O pouso foi "
                    + (r.contem("PousoDeEmergencia;-;CONFIRMADO") ? "confirmado." : "não confirmado.") : " O drone não decolou.");
        } else if (preparacao != null) {
            categoria = "sem-conexao"; cor = VERMELHO; fundo = VERMELHO_CLARO;
            texto = "Não foi possível preparar o drone: " + resultadoDa(preparacao).replace("FALHA: ", "")
                    + ". Nenhum comando de voo foi enviado.";
        } else if (falha != null) {
            categoria = "falha-tratada"; cor = VERMELHO; fundo = VERMELHO_CLARO;
            texto = "Falha de comunicação tratada: " + acaoDa(falha) + " ficou sem resposta, não foi repetida, e o pouso de emergência foi "
                    + (r.contem("PousoDeEmergencia;-;CONFIRMADO") ? "confirmado." : "não confirmado.");
        } else if (erro != null) {
            categoria = "erro-do-drone"; cor = VERMELHO; fundo = VERMELHO_CLARO;
            boolean naDecolagem = erro.contains(";Decolar;");
            texto = "O drone recusou " + acaoDa(erro) + ": " + resultadoDa(erro).replace("ERRO: ", "") + ". A missão parou"
                    + (naDecolagem ? " e o drone não decolou." : " e o pouso de emergência foi "
                    + (r.contem("PousoDeEmergencia;-;CONFIRMADO") ? "confirmado." : "não confirmado."));
        } else if (ok) {
            // A missão só termina bem se todas as ações foram confirmadas: o retângulo inteiro.
            categoria = "sucesso"; cor = VERDE; fundo = VERDE_CLARO;
            int comp = (int) comprimento.getValue(), larg = (int) largura.getValue();
            texto = "Missão concluída: " + 2 * (comp + larg) + " cm percorridos, área de "
                    + String.format("%,d", comp * larg).replace(',', '.') + " cm², o drone voltou à base e pousou.";
        } else {
            categoria = "erro"; cor = VERMELHO; fundo = VERMELHO_CLARO;
            texto = "A missão não foi concluída. Veja o relatório abaixo.";
        }
        if (esperado != null) {
            boolean confere = esperado.equals(categoria);
            texto = nomeTeste + (confere ? " aprovado · " : " com resultado diferente do esperado · ") + texto;
            if (confere) { cor = VERDE; fundo = VERDE_CLARO; }
        }
        mostrarResultado(cor, fundo, texto);
        painel.definirAviso(cor == VERDE ? "✓ " + (nomeTeste != null ? nomeTeste + " aprovado" : "Missão concluída") : "");
    }

    /** Linha do relatório: horario;acao;parametro;resultado;duracao_s. */
    private static String acaoDa(String linha) {
        String[] campos = linha.split(";");
        return campos[1] + (campos[2].equals("-") ? "" : " " + campos[2]);
    }

    private static String resultadoDa(String linha) { return linha.split(";")[3]; }

    /**
     * Pontos no chão por onde a missão vai passar. Em vez de olhar o tipo de cada ação, ensaia a
     * missão em um DroneSimulado e anota a posição depois de cada ação: polimorfismo de novo.
     */
    private static List<double[]> rotaPlanejada(Missao missao) {
        List<double[]> pontos = new ArrayList<>();
        pontos.add(new double[]{0, 0});
        DroneSimulado ensaio = new DroneSimulado(100);
        ensaio.conectar();
        for (AcaoDeVoo acao : missao.getAcoes()) {
            try {
                acao.executar(ensaio);
            } catch (FalhaDroneException e) {
                break;
            }
            double[] ultimo = pontos.get(pontos.size() - 1);
            if (Math.hypot(ensaio.getX() - ultimo[0], ensaio.getY() - ultimo[1]) > 0.001)
                pontos.add(new double[]{ensaio.getX(), ensaio.getY()});
        }
        return pontos;
    }

    private void salvarAutomatico(RelatorioMissao relatorio) {
        try {
            Path arquivo = relatorio.salvarNaPasta(Paths.get("relatorios"));
            logar("Relatório salvo em " + arquivo.toAbsolutePath());
        } catch (IOException e) {
            logar("Não foi possível salvar o relatório: " + e.getMessage());
        }
    }

    private void salvarRelatorio() {
        RelatorioMissao r = ultimoRelatorio != null ? ultimoRelatorio : relatorioManual;
        if (r == null) { JOptionPane.showMessageDialog(this, "Execute uma missão antes de salvar o relatório."); return; }
        JFileChooser escolha = new JFileChooser();
        escolha.setSelectedFile(new java.io.File("relatorio.csv"));
        if (escolha.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            r.salvar(escolha.getSelectedFile().toPath());
            logar("Relatório salvo em " + escolha.getSelectedFile().getAbsolutePath());
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Não foi possível salvar: " + e.getMessage());
        }
    }

    private void limpar() {
        log.setText("");
        painel.prepararPlano(Collections.singletonList(new double[]{0, 0}));
        ultimaBateria = null;
        mostrarResultado(CINZA, CINZA_CLARO, "Tela limpa.");
    }

    // ------------------------------------------------------------ classe Testes

    /** Roda Testes.main, a mesma classe do PowerShell, e mostra a saída no log. */
    private void rodarClasseTestes() {
        logar("");
        logar("=== Teste 6 · classe Testes ===");
        ocupado(true);
        mostrarResultado(INFO, INFO_CLARO, "Rodando a classe Testes… leva uns 10 segundos.");
        new SwingWorker<String, Void>() {
            private Throwable falha;
            @Override protected String doInBackground() throws UnsupportedEncodingException {
                PrintStream antes = System.out;
                ByteArrayOutputStream tudo = new ByteArrayOutputStream();
                PrintStream captura = new PrintStream(new OutputStream() {
                    private final ByteArrayOutputStream linha = new ByteArrayOutputStream();
                    @Override public void write(int b) {
                        tudo.write(b);
                        if (b == '\n') { logar(new String(linha.toByteArray(), StandardCharsets.UTF_8).replaceAll("\\s+$", "")); linha.reset(); }
                        else linha.write(b);
                    }
                }, true, "UTF-8");
                System.setOut(captura);
                try { Testes.main(new String[0]); } catch (Throwable t) { falha = t; } finally { System.setOut(antes); }
                return new String(tudo.toByteArray(), StandardCharsets.UTF_8);
            }
            @Override protected void done() {
                String saida;
                try { saida = get(); } catch (Exception e) { saida = ""; }
                long passou = Arrays.stream(saida.split("\\R")).filter(l -> l.startsWith(">>> PASSOU")).count();
                if (falha == null) {
                    mostrarResultado(VERDE, VERDE_CLARO, "Teste 6 aprovado · a classe Testes terminou com " + passou + " verificações PASSOU.");
                    painel.definirAviso("✓ Teste 6 aprovado: " + passou + " verificações");
                } else {
                    logar(">>> " + falha.getMessage());
                    mostrarResultado(VERMELHO, VERMELHO_CLARO, "A classe Testes parou: " + falha.getMessage());
                }
                ocupado(false);
            }
        }.execute();
    }

    // ------------------------------------------------------------ controle manual

    private void conectarManual() {
        fecharDroneManual();
        boolean real = modo.getSelectedIndex() == 1;
        logar("");
        logar("=== Controle manual" + (real ? " · Tello real" : " · drone simulado") + " ===");
        relatorioManual = new RelatorioNaTela(this::logar);
        ultimoRelatorio = relatorioManual;
        ultimaBateria = null;
        try {
            droneManual = real ? new DroneTello(pausaMs(), this::avisoDoTello)
                               : new DroneSimulado((int) bateria.getValue(), (int) avancoSemResposta.getValue());
        } catch (IllegalArgumentException e) {
            relatorioManual.registrar("Validacao", "-", "RECUSADA: " + e.getMessage());
            return;
        }
        manualReal = real;
        droneManualNaTela = new DroneNaTela(droneManual, painel, real ? () -> 4.0 : this::fatorVelocidade, b -> ultimaBateria = b);
        painel.prepararPlano(Collections.singletonList(new double[]{0, 0}));
        executarManual(() -> { droneManualNaTela.conectar(); return new String[]{"Conectar", "-", "OK"}; });
    }

    /** Cada botão usa as próprias ações do trabalho: Decolar, Avancar, GirarDireita e Pousar. */
    private void manual(String comando) {
        if (droneManualNaTela == null) {
            JOptionPane.showMessageDialog(this, "Clique em Conectar primeiro.");
            return;
        }
        if (comando.equals("decolar") && manualReal) {
            int r = JOptionPane.showConfirmDialog(this, "Decolar o drone real? Use área livre e supervisão.\n"
                    + "Depois de decolar, o Tello pousa sozinho se ficar 15 s sem receber comando.", "Drone real",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (r != JOptionPane.YES_OPTION) return;
        }
        executarManual(() -> {
            if (comando.equals("bateria")) {
                int b = droneManualNaTela.consultarBateria();
                return new String[]{"ConsultarBateria", "-", b + "%"};
            }
            AcaoDeVoo acao;
            if (comando.equals("decolar")) acao = new Decolar();
            else if (comando.equals("avancar")) acao = new Avancar((int) distanciaManual.getValue());
            else if (comando.equals("girar")) acao = new GirarDireita(90);
            else acao = new Pousar();
            acao.executar(droneManualNaTela);
            return new String[]{acao.nome(), acao.parametro(), "OK"};
        });
    }

    private interface Passo { String[] executar() throws FalhaDroneException; }

    private void executarManual(Passo passo) {
        ocupado(true);
        manualOcupado = true;
        new SwingWorker<String[], Void>() {
            @Override protected String[] doInBackground() {
                try { return passo.executar(); }
                catch (FalhaComunicacaoException e) { return new String[]{"Comando", "-", "NAO CONFIRMADA: " + e.getMessage()}; }
                catch (FalhaDroneException e) { return new String[]{"Comando", "-", "ERRO: " + e.getMessage()}; }
                catch (IllegalArgumentException e) { return new String[]{"Validacao", "-", "RECUSADA: " + e.getMessage()}; }
            }
            @Override protected void done() {
                try {
                    String[] l = get();
                    relatorioManual.registrar(l[0], l[1], l[2]);
                    boolean ok = !l[2].startsWith("ERRO") && !l[2].startsWith("NAO") && !l[2].startsWith("RECUSADA");
                    boolean noAr = manualReal && ok && Arrays.asList("Decolar", "Avancar", "GirarDireita").contains(l[0]);
                    mostrarResultado(ok ? VERDE : VERMELHO, ok ? VERDE_CLARO : VERMELHO_CLARO,
                            ok ? "Comando executado com sucesso: " + l[0] + (l[1].equals("-") ? "" : " " + l[1])
                                    + (l[2].equals("OK") ? "" : " · " + l[2])
                                    + (noAr ? " · O Tello pousa sozinho se ficar 15 s sem comando." : "")
                               : "O comando não foi executado: " + l[2]);
                } catch (Exception e) {
                    logar("Erro inesperado: " + e.getMessage());
                }
                ocupado(false);
                manualOcupado = false;
                if (fecharAoTerminar) encerrar();
            }
        }.execute();
    }

    private void fecharDroneManual() {
        if (droneManual != null) droneManual.close();
        droneManual = null;
        droneManualNaTela = null;
    }

    // ------------------------------------------------------------ parar e fechar

    /** Botão Pousar agora: a ação em andamento termina e o drone pousa. */
    private void pousarAgora() {
        Missao emCurso = missaoEmExecucao;
        if (emCurso == null) return;
        emCurso.interromper();
        pousarAgora.setEnabled(false);
        logar("Operador pediu para pousar agora.");
        mostrarResultado(LARANJA, LARANJA_CLARO, "Pousar agora: o drone termina o movimento em andamento e pousa em seguida.");
    }

    /**
     * Fechar a janela no meio de um voo: primeiro o drone termina o movimento e pousa, depois o
     * programa fecha. Um segundo clique no X fecha na hora; mesmo assim o DroneTello manda land.
     */
    private void fechar() {
        Missao emCurso = missaoEmExecucao;
        if ((emCurso != null || manualOcupado) && !fecharAoTerminar) {
            fecharAoTerminar = true;
            if (emCurso != null) emCurso.interromper();
            pousarAgora.setEnabled(false);
            mostrarResultado(LARANJA, LARANJA_CLARO, "Fechando: o drone termina o movimento em andamento"
                    + (emCurso != null ? " e pousa" : "") + ", e o programa fecha em seguida. Clique no X de novo para fechar na hora.");
            return;
        }
        encerrar();
    }

    private void encerrar() {
        Drone emMissao = droneEmMissao;
        if (emMissao != null) emMissao.close(); // o DroneTello manda land se o drone puder estar no ar
        fecharDroneManual();
        dispose();
        System.exit(0);
    }

    // ------------------------------------------------------------ início

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignorado) { }
        SwingUtilities.invokeLater(() -> new TelaMissao().setVisible(true));
    }

    /** Só para testes automáticos da tela: executa um botão de teste. */
    void clicarTeste(String nome) {
        switch (nome) {
            case "t1": teste("Teste 1", 1, 80, 0, 500, 100, 60, "sucesso"); break;
            case "t2": teste("Teste 2", 1, 80, 0, 500, 100, 10, "recusa-medida"); break;
            case "t3": teste("Teste 3", 1, 29, 0, 500, 100, 60, "recusa-bateria"); break;
            case "t4": teste("Teste 4", 1, 30, 0, 500, 100, 60, "sucesso"); break;
            case "t5": teste("Teste 5", 1, 80, 2, 500, 100, 60, "falha-tratada"); break;
            case "t7": teste("Teste 7", 2, 80, 0, 150, 200, 60, "recusa-medida"); break;
            case "t6": rodarClasseTestes(); break;
            default: break;
        }
    }

    String textoResultado() { return (String) resultado.getClientProperty("texto"); }
    String textoLog() { return log.getText(); }
    void definirVelocidade(int indice) { velocidade.setSelectedIndex(indice); }
}
