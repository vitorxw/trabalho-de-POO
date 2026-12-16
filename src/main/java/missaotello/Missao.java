package missaotello;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Conhece o percurso: guarda a lista de ações na ordem e executa cada uma sobre o drone
 * escolhido. Também mede quanto cada etapa levou e registra tudo no relatório.
 */
public class Missao {
    public static final int BATERIA_MINIMA = 30;
    private final List<AcaoDeVoo> acoes;
    private volatile boolean interrompida;

    private Missao(List<AcaoDeVoo> acoes) { this.acoes = Collections.unmodifiableList(new ArrayList<>(acoes)); }

    /** Retângulo do enunciado: decolar, duas vezes avançar e girar nos dois lados, e pousar. */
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

    /**
     * Estimativa do tempo da missão no Tello real: conexão e bateria, o tempo de cada ação até o ok
     * e a pausa depois de cada movimento, que acontece entre uma ação e a seguinte.
     */
    public int tempoEstimadoNoTelloMs(int pausaAposMovimentoMs) {
        int total = 1000;
        for (AcaoDeVoo acao : acoes) total += acao.tempoEstimadoNoTelloMs();
        return total + pausaAposMovimentoMs * (acoes.size() - 1);
    }

    /**
     * Pede para a missão parar, por exemplo pelo botão Pousar agora. Pode ser chamado de outra
     * thread: a ação em andamento termina, porque o Tello recusa comandos enquanto se move, e
     * então o drone pousa.
     */
    public void interromper() { interrompida = true; }

    /**
     * Conecta, confere a bateria e executa as ações na ordem. Cada ação só começa depois que a
     * anterior foi confirmada pelo drone. Se uma ação falha, nada é repetido: a missão para e o
     * drone tenta pousar.
     */
    public boolean executar(Drone drone, RelatorioMissao relatorio) {
        interrompida = false;
        try {
            long inicio = System.nanoTime();
            drone.conectar();
            relatorio.registrar("Conectar", "-", "OK", desde(inicio));
            inicio = System.nanoTime();
            int bateria = drone.consultarBateria();
            relatorio.registrar("ConsultarBateria", "-", bateria + "%", desde(inicio));
            if (bateria < BATERIA_MINIMA) {
                relatorio.registrar("Missao", "-", "RECUSADA: bateria " + bateria + "% abaixo de " + BATERIA_MINIMA + "%");
                return false;
            }
        } catch (FalhaDroneException e) {
            relatorio.registrar("Preparacao", "-", "FALHA: " + e.getMessage());
            return false;
        }
        boolean decolou = false;
        for (AcaoDeVoo acao : acoes) {
            if (interrompida) {
                relatorio.registrar("Missao", "-", "INTERROMPIDA pelo operador");
                if (decolou) pousoDeEmergencia(drone, relatorio);
                return false;
            }
            decolou = true; // a partir da primeira ação o drone pode estar no ar
            long inicio = System.nanoTime();
            try {
                acao.executar(drone);
                relatorio.registrar(acao.nome(), acao.parametro(), "OK", desde(inicio));
            } catch (FalhaComunicacaoException e) {
                relatorio.registrar(acao.nome(), acao.parametro(), "NAO CONFIRMADA: " + e.getMessage(), desde(inicio));
                pousoDeEmergencia(drone, relatorio);
                return false;
            } catch (FalhaDroneException e) {
                relatorio.registrar(acao.nome(), acao.parametro(), "ERRO: " + e.getMessage(), desde(inicio));
                pousoDeEmergencia(drone, relatorio);
                return false;
            }
        }
        return true;
    }

    private void pousoDeEmergencia(Drone drone, RelatorioMissao relatorio) {
        long inicio = System.nanoTime();
        try {
            new Pousar().executar(drone);
            relatorio.registrar("PousoDeEmergencia", "-", "CONFIRMADO", desde(inicio));
        } catch (FalhaDroneException e) {
            relatorio.registrar("PousoDeEmergencia", "-", "NAO CONFIRMADO: " + e.getMessage(), desde(inicio));
        }
    }

    private static long desde(long inicioNano) { return (System.nanoTime() - inicioNano) / 1000000; }
}
