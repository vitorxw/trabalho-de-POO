public class Avancar extends AcaoDeVoo {
    private final int cm;
    public Avancar(int cm) {
        if (cm < 20 || cm > 500) throw new IllegalArgumentException("Distância deve ser de 20 a 500 cm: " + cm);
        this.cm = cm;
    }
    @Override public void executar(Drone d) throws FalhaDroneException { d.avancar(cm); }
    @Override public String parametro() { return cm + " cm"; }
}
