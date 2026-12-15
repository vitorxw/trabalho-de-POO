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
