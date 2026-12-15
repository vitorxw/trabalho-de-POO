public abstract class AcaoDeVoo {
    public abstract void executar(Drone drone) throws FalhaDroneException;
    public String parametro() { return "-"; }
    public String nome() { return getClass().getSimpleName(); }
    @Override public String toString() { return nome() + " " + parametro(); }
}
