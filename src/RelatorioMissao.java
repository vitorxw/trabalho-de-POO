import java.util.Collections;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class RelatorioMissao {
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final List<String> linhas = new ArrayList<>();

    public void registrar(String acao, String parametro, String resultado) {
        String linha = String.join(";", LocalDateTime.now().format(HORA), acao, parametro,
                resultado.replace(';', ','));
        linhas.add(linha);
        System.out.println(linha);
    }

    public List<String> getLinhas() { return Collections.unmodifiableList(new ArrayList<>(linhas)); }

    public void salvar(Path arquivo) throws IOException {
        List<String> saida = new ArrayList<>();
        saida.add("horario;acao;parametro;resultado");
        saida.addAll(linhas);
        Files.write(arquivo, saida);
    }
}
