package missaotello;

public class Pousar extends AcaoDeVoo {
    @Override public void executar(Drone d) throws FalhaDroneException { d.pousar(); }

    /** O Tello desce e só responde ok depois de desligar os motores, uns 5 s. */
    @Override public int tempoEstimadoNoTelloMs() { return 5000; }
}
