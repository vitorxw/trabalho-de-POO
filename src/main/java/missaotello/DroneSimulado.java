package missaotello;

/**
 * Drone de mentira para validar a missão sem voar. Guarda posição, orientação, bateria e se
 * está voando, e pode ser configurado para deixar um avanço sem resposta, como no teste 5.
 */
public class DroneSimulado implements Drone {
    private final int bateria;
    private final int avancoSemResposta; // 0 = nenhuma falha
    private double x, y, distancia;
    private int orientacao, avancos;
    private boolean conectado, voando;

    public DroneSimulado(int bateria) { this(bateria, 0); }

    public DroneSimulado(int bateria, int avancoSemResposta) {
        if (bateria < 0 || bateria > 100) throw new IllegalArgumentException("Bateria deve ser de 0 a 100: " + bateria);
        if (avancoSemResposta < 0) throw new IllegalArgumentException("Avanço sem resposta deve ser 0 ou mais: " + avancoSemResposta);
        this.bateria = bateria;
        this.avancoSemResposta = avancoSemResposta;
    }

    @Override public void conectar() { conectado = true; }

    @Override public int consultarBateria() throws FalhaDroneException {
        exigir(conectado, "não conectado");
        return bateria;
    }

    @Override public void decolar() throws FalhaDroneException {
        exigir(conectado && !voando, "não é possível decolar");
        voando = true;
    }

    @Override public void avancar(int cm) throws FalhaDroneException {
        exigir(voando, "drone no solo");
        if (++avancos == avancoSemResposta) throw new FalhaComunicacaoException("sem resposta (simulada)");
        x += cm * Math.cos(Math.toRadians(orientacao));
        y += cm * Math.sin(Math.toRadians(orientacao));
        distancia += cm;
    }

    @Override public void girarDireita(int graus) throws FalhaDroneException {
        exigir(voando, "drone no solo");
        orientacao = (orientacao + graus) % 360;
    }

    @Override public void pousar() throws FalhaDroneException {
        exigir(voando, "drone já está no solo");
        voando = false;
    }

    private void exigir(boolean condicao, String erro) throws FalhaDroneException {
        if (!condicao) throw new FalhaDroneException(erro);
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getDistancia() { return distancia; }
    public int getOrientacao() { return orientacao; }
    public boolean isVoando() { return voando; }
}
