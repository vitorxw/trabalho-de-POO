package missaotello;

/**
 * Foto do drone em um instante: posição no chão, altura, direção e se está voando.
 * É imutável: os atributos são private final, então cada movimento gera um novo EstadoVoo.
 * Medidas em centímetros e graus. Direção 0 aponta para a frente, e o giro à direita soma graus.
 */
public final class EstadoVoo {

    private final double x;
    private final double y;
    private final double altura;
    private final double direcao;
    private final boolean voando;

    public EstadoVoo(double x, double y, double altura, double direcao, boolean voando) {
        this.x = x;
        this.y = y;
        this.altura = altura;
        this.direcao = direcao;
        this.voando = voando;
    }

    public double x() { return x; }
    public double y() { return y; }
    public double altura() { return altura; }
    public double direcao() { return direcao; }
    public boolean voando() { return voando; }

    public static final EstadoVoo NO_SOLO = new EstadoVoo(0, 0, 0, 0, false);

    /** Estado intermediário entre este e o destino, com p indo de 0 a 1. */
    public EstadoVoo ate(EstadoVoo destino, double p) {
        double s = p * p * (3 - 2 * p); // começa e termina suave
        return new EstadoVoo(
                x + (destino.x - x) * s,
                y + (destino.y - y) * s,
                altura + (destino.altura - altura) * s,
                direcao + (destino.direcao - direcao) * s,
                p < 1 ? voando || destino.voando : destino.voando);
    }

    public EstadoVoo comPosicao(double novoX, double novoY) { return new EstadoVoo(novoX, novoY, altura, direcao, voando); }
    public EstadoVoo comAltura(double novaAltura, boolean estaVoando) { return new EstadoVoo(x, y, novaAltura, direcao, estaVoando); }
    public EstadoVoo comDirecao(double novaDirecao) { return new EstadoVoo(x, y, altura, novaDirecao, voando); }
}
