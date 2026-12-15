public interface Drone {
    void conectar() throws FalhaDroneException;
    int consultarBateria() throws FalhaDroneException;
    void decolar() throws FalhaDroneException;
    void avancar(int cm) throws FalhaDroneException;
    void girarDireita(int graus) throws FalhaDroneException;
    void pousar() throws FalhaDroneException;
}
