package missaotello;

/**
 * O comando foi enviado e a resposta não chegou. Não dá para saber se o drone executou e a
 * confirmação se perdeu, ou se o comando nem chegou. Por isso o comando nunca é repetido.
 */
public class FalhaComunicacaoException extends FalhaDroneException {
    public FalhaComunicacaoException(String mensagem) { super(mensagem); }
}
