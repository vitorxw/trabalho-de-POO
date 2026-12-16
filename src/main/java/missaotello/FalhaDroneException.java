package missaotello;

/** O drone recusou ou não pôde executar uma operação. */
public class FalhaDroneException extends Exception {
    public FalhaDroneException(String mensagem) { super(mensagem); }
}
