package missaotello;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Versão de terminal do programa. Todas as perguntas são feitas antes da decolagem, porque o
 * Tello pousa sozinho se ficar 15 segundos sem receber comando.
 */
public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        RelatorioMissao relatorio = new RelatorioMissao();
        Drone drone = null;
        try {
            int modo = ler(in, "Modo (1 = simulado, 2 = Tello real): ");
            int maximo = 500;
            if (modo == 1) {
                int bateria = ler(in, "Bateria simulada (%): ");
                int falha = ler(in, "Avanço sem resposta (0 = nenhum): ");
                drone = new DroneSimulado(bateria, falha);
            } else if (modo == 2) {
                maximo = ler(in, "Lado máximo permitido pelo professor (cm): ");
                drone = new DroneTello();
            } else {
                throw new IllegalArgumentException("Modo inválido: digite 1 ou 2");
            }

            Missao missao = Missao.retangulo(ler(in, "Comprimento (cm): "), ler(in, "Largura (cm): "), maximo);
            System.out.println("Sequência planejada:");
            for (AcaoDeVoo acao : missao.getAcoes()) System.out.println("  " + acao);
            System.out.println("Tempo estimado no Tello real: cerca de "
                    + DroneTello.segundos(missao.tempoEstimadoNoTelloMs(DroneTello.PAUSA_PADRAO_MS))
                    + ". Cada comando espera o ok do drone, e cada movimento tem uma pausa de "
                    + DroneTello.segundos(DroneTello.PAUSA_PADRAO_MS) + " antes do próximo.");
            if (modo == 2) System.out.println("Antes de confirmar: computador no Wi-Fi TELLO, área livre e drone"
                    + " sobre piso plano e iluminado.");
            System.out.print("Confirmar decolagem? (s/n): ");
            if (in.next().trim().equalsIgnoreCase("s")) {
                boolean ok = missao.executar(drone, relatorio);
                System.out.println(ok ? "Missão concluída." : "Missão não concluída.");
            } else {
                relatorio.registrar("Missao", "-", "CANCELADA pelo operador");
            }
        } catch (IllegalArgumentException e) {
            relatorio.registrar("Validacao", "-", "RECUSADA: " + e.getMessage());
        } catch (NoSuchElementException e) {
            relatorio.registrar("Missao", "-", "CANCELADA: a entrada de dados terminou");
        } finally {
            if (drone != null) drone.close();
            try {
                Path arquivo = relatorio.salvarNaPasta(Paths.get("relatorios"));
                System.out.println("Relatório salvo em " + arquivo.toAbsolutePath());
            } catch (IOException e) {
                System.out.println("Não foi possível salvar o relatório: " + e.getMessage());
            }
        }
    }

    private static int ler(Scanner in, String pergunta) {
        System.out.print(pergunta);
        String texto = in.next().trim();
        try {
            return Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Número inteiro inválido: " + texto);
        }
    }
}
