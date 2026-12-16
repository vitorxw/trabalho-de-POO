package missaotello;

import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;

/**
 * Envolve qualquer Drone, simulado ou real, e mostra cada movimento no PainelVoo.
 * Implementa a mesma interface Drone, então a Missao usa este objeto sem saber que ele existe:
 * cada operação é repassada ao drone de verdade e, depois que ele confirma, o desenho anda junto.
 * Exemplo de composição e polimorfismo: nenhuma classe do trabalho precisou mudar.
 */
public class DroneNaTela implements Drone {
    private static final int ALTURA_DE_VOO = 80;

    private final Drone drone;
    private final PainelVoo painel;
    private final DoubleSupplier velocidade;
    private final IntConsumer aoLerBateria;
    private EstadoVoo estado = EstadoVoo.NO_SOLO;

    public DroneNaTela(Drone drone, PainelVoo painel, DoubleSupplier velocidade, IntConsumer aoLerBateria) {
        this.drone = drone;
        this.painel = painel;
        this.velocidade = velocidade;
        this.aoLerBateria = aoLerBateria;
    }

    public EstadoVoo getEstado() { return estado; }

    @Override public void conectar() throws FalhaDroneException { drone.conectar(); }

    @Override public int consultarBateria() throws FalhaDroneException {
        int bateria = drone.consultarBateria();
        aoLerBateria.accept(bateria);
        return bateria;
    }

    @Override public void decolar() throws FalhaDroneException {
        drone.decolar();
        animar(estado.comAltura(ALTURA_DE_VOO, true), 1400);
    }

    @Override public void avancar(int cm) throws FalhaDroneException {
        try {
            drone.avancar(cm);
        } catch (FalhaComunicacaoException e) {
            painel.marcarFalha();
            throw e;
        }
        double rad = Math.toRadians(estado.direcao());
        double x = estado.x() + cm * Math.cos(rad), y = estado.y() + cm * Math.sin(rad);
        animar(estado.comPosicao(x, y), 500 + cm * 12);
        painel.adicionarPonto(x, y);
    }

    @Override public void girarDireita(int graus) throws FalhaDroneException {
        drone.girarDireita(graus);
        animar(estado.comDirecao(estado.direcao() + graus), 400 + graus * 8);
    }

    @Override public void pousar() throws FalhaDroneException {
        drone.pousar();
        animar(estado.comAltura(0, false), 1400);
    }

    @Override public void close() { drone.close(); }

    /** Move o desenho do estado atual até o destino, quadro a quadro, na thread da missão. */
    private void animar(EstadoVoo destino, int milissegundos) {
        double fator = velocidade.getAsDouble();
        EstadoVoo inicio = estado;
        if (fator > 0) {
            long duracao = (long) (milissegundos / fator), t0 = System.currentTimeMillis();
            while (true) {
                double p = Math.min(1, (System.currentTimeMillis() - t0) / (double) duracao);
                painel.mostrar(inicio.ate(destino, p));
                if (p >= 1) break;
                try { Thread.sleep(16); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            }
        }
        estado = destino;
        painel.mostrar(destino);
    }
}
