import java.nio.file.Paths;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws IOException {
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
            } else throw new IllegalArgumentException("Modo inválido");

            Missao missao = Missao.retangulo(ler(in, "Comprimento (cm): "), ler(in, "Largura (cm): "), maximo);
            System.out.println("Sequência planejada:");
            missao.getAcoes().forEach(a -> System.out.println("  " + a));
            System.out.print("Confirmar decolagem? (s/n): ");
            if (in.next().equalsIgnoreCase("s")) {
                boolean ok = missao.executar(drone, relatorio);
                System.out.println(ok ? "Missão concluída." : "Missão não concluída.");
            } else relatorio.registrar("Missao", "-", "CANCELADA pelo operador");
        } catch (IllegalArgumentException e) {
            relatorio.registrar("Validacao", "-", "RECUSADA: " + e.getMessage());
        } finally {
            if (drone instanceof DroneTello) ((DroneTello) drone).close();
            relatorio.salvar(Paths.get("relatorio_" + System.currentTimeMillis() + ".csv"));
        }
    }

    private static int ler(Scanner in, String pergunta) {
        System.out.print(pergunta);
        String texto = in.next();
        try { return Integer.parseInt(texto); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Número inteiro inválido: " + texto); }
    }
}
