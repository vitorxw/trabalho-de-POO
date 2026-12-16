package missaotello;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Registra horário, ação, parâmetro, resultado e quanto a etapa levou até ser confirmada.
 * No fim grava tudo em um arquivo .csv separado por ponto e vírgula, que abre no Excel.
 */
public class RelatorioMissao {
    public static final String CABECALHO = "horario;acao;parametro;resultado;duracao_s";
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter NOME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private final List<String> linhas = new ArrayList<>();

    /** Registra uma linha sem duração, como validação, recusa ou cancelamento. */
    public void registrar(String acao, String parametro, String resultado) {
        registrar(acao, parametro, resultado, -1);
    }

    /** duracaoMs é o tempo da etapa até a confirmação; -1 quando não se aplica. */
    public void registrar(String acao, String parametro, String resultado, long duracaoMs) {
        String duracao = duracaoMs < 0 ? "-" : String.format(Locale.forLanguageTag("pt-BR"), "%.1f", duracaoMs / 1000.0);
        String linha = String.join(";", LocalDateTime.now().format(HORA), campo(acao), campo(parametro),
                campo(resultado), duracao);
        linhas.add(linha);
        System.out.println(linha);
        aoRegistrar(linha);
    }

    /** Ponto de extensão: a janela do programa sobrescreve para mostrar cada linha na tela. */
    protected void aoRegistrar(String linha) { }

    public List<String> getLinhas() { return Collections.unmodifiableList(new ArrayList<>(linhas)); }

    /** Grava o relatório no arquivo, com cabeçalho. Cria a pasta se ela não existir. */
    public void salvar(Path arquivo) throws IOException {
        Path pasta = arquivo.toAbsolutePath().getParent();
        if (pasta != null) Files.createDirectories(pasta);
        List<String> saida = new ArrayList<>();
        saida.add("﻿" + CABECALHO); // marca UTF-8 para o Excel mostrar os acentos
        saida.addAll(linhas);
        Files.write(arquivo, saida, StandardCharsets.UTF_8);
    }

    /** Grava em pasta/relatorio_data_hora.csv e devolve o caminho do arquivo. */
    public Path salvarNaPasta(Path pasta) throws IOException {
        String base = "relatorio_" + LocalDateTime.now().format(NOME);
        Path arquivo = pasta.resolve(base + ".csv");
        for (int i = 2; Files.exists(arquivo); i++) arquivo = pasta.resolve(base + "_" + i + ".csv");
        salvar(arquivo);
        return arquivo;
    }

    private static String campo(String texto) {
        return texto.replace(';', ',').replace('\r', ' ').replace('\n', ' ');
    }
}
