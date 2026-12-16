package missaotello;

/**
 * Operações que a missão precisa de qualquer drone. DroneSimulado e DroneTello implementam esta
 * interface, então a mesma Missao funciona com os dois sem saber qual está usando.
 */
public interface Drone extends AutoCloseable {
    void conectar() throws FalhaDroneException;
    int consultarBateria() throws FalhaDroneException;
    void decolar() throws FalhaDroneException;
    void avancar(int cm) throws FalhaDroneException;
    void girarDireita(int graus) throws FalhaDroneException;
    void pousar() throws FalhaDroneException;

    /** Libera a conexão com o drone. O drone simulado não tem nada para fechar. */
    @Override default void close() { }
}
