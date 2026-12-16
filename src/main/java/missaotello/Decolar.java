package missaotello;

public class Decolar extends AcaoDeVoo {
    @Override public void executar(Drone d) throws FalhaDroneException { d.decolar(); }

    /** O Tello sobe cerca de 1 m e só responde ok depois de estabilizar, uns 7 s. */
    @Override public int tempoEstimadoNoTelloMs() { return 7000; }
}
