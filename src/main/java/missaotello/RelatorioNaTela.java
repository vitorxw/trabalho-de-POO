package missaotello;

import java.util.function.Consumer;

/**
 * O mesmo relatório do trabalho, que também entrega cada linha para a tela.
 * Herda de RelatorioMissao e sobrescreve aoRegistrar: a linha é montada e guardada pela
 * classe mãe, e depois enviada para quem estiver mostrando o log.
 */
public class RelatorioNaTela extends RelatorioMissao {
    private final Consumer<String> aoRegistrar;

    public RelatorioNaTela(Consumer<String> aoRegistrar) { this.aoRegistrar = aoRegistrar; }

    @Override protected void aoRegistrar(String linha) { aoRegistrar.accept(linha); }

    /** Verdadeiro se alguma linha do relatório contém o texto. */
    public boolean contem(String texto) { return linhaCom(texto) != null; }

    /** Primeira linha que contém o texto, ou null. */
    public String linhaCom(String texto) {
        for (String linha : getLinhas()) if (linha.contains(texto)) return linha;
        return null;
    }
}
