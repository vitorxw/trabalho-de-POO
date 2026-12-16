package missaotello;

/**
 * Uma ação da missão. Cada subclasse sabe executar a si mesma sobre qualquer Drone, então a
 * Missao só chama acao.executar(drone), sem if ou switch para descobrir o tipo da ação.
 */
public abstract class AcaoDeVoo {
    public abstract void executar(Drone drone) throws FalhaDroneException;

    /** Estimativa de quanto o Tello real leva para concluir a ação e responder ok. */
    public abstract int tempoEstimadoNoTelloMs();

    public String parametro() { return "-"; }
    public String nome() { return getClass().getSimpleName(); }
    @Override public String toString() { return nome() + " " + parametro(); }
}
