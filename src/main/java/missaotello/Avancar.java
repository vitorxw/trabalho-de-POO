package missaotello;

public class Avancar extends AcaoDeVoo {
    private final int cm;

    public Avancar(int cm) {
        if (cm < 20 || cm > 500) throw new IllegalArgumentException("Distância deve ser de 20 a 500 cm: " + cm);
        this.cm = cm;
    }

    @Override public void executar(Drone d) throws FalhaDroneException { d.avancar(cm); }

    /** 1 s para acelerar e frear, mais o trajeto a cerca de 40 cm/s. */
    @Override public int tempoEstimadoNoTelloMs() { return 1000 + cm * 25; }

    @Override public String parametro() { return cm + " cm"; }
}
