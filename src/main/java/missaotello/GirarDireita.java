package missaotello;

public class GirarDireita extends AcaoDeVoo {
    private final int graus;

    public GirarDireita(int graus) {
        if (graus < 1 || graus > 360) throw new IllegalArgumentException("Giro deve ser de 1 a 360 graus: " + graus);
        this.graus = graus;
    }

    @Override public void executar(Drone d) throws FalhaDroneException { d.girarDireita(graus); }

    /** Cerca de 2 s para 90 graus. */
    @Override public int tempoEstimadoNoTelloMs() { return 1000 + graus * 11; }

    @Override public String parametro() { return graus + " graus"; }
}
