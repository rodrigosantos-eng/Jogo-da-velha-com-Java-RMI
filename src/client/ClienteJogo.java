package client;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.IJogo;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.util.Locale;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class ClienteJogo {
    private final IJogo jogo;
    private final String token;
    private String ultimaExibicao = "";
    private String avisoTurno = "";
    private boolean conexaoPerdida;

    private ClienteJogo(IJogo jogo, String token) {
        this.jogo = jogo;
        this.token = token;
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        String reconexao = args.length > 1 && !args[1].isBlank() ? args[1] : null;
        try (Scanner entrada = new Scanner(System.in)) {
            IJogo jogo = (IJogo) LocateRegistry.getRegistry(host, 1099).lookup("JogoService");
            String nome = null;
            if (reconexao == null) {
                System.out.println("Digite seu nome:");
                if (!entrada.hasNextLine()) return;
                nome = entrada.nextLine();
            }
            var sessao = jogo.conectar(nome, reconexao);
            System.out.println("Você entrou como " + Apresentacao.jogador(sessao.jogadorId()));
            System.out.println("Token privado para reconexão: " + sessao.token());
            System.out.println("Comandos: e POSIÇÃO POSIÇÃO, p (pronto após ler), j CASA, c CARTA [ORIGEM [DESTINO]], r, estado, q");
            new ClienteJogo(jogo, sessao.token()).executar(entrada);
        } catch (Exception erro) {
            System.err.println("Falha ao entrar: " + erro.getMessage());
        }
    }

    private void executar(Scanner entrada) {
        var polling = Executors.newSingleThreadScheduledExecutor();
        try {
            consultar(true);
            polling.scheduleAtFixedRate(() -> consultar(false), 0, 250, TimeUnit.MILLISECONDS);
            while (entrada.hasNextLine()) {
                String linha = entrada.nextLine().strip().toUpperCase(Locale.ROOT);
                if (linha.equals("Q")) break;
                if (!linha.isEmpty()) comando(linha.split("\\s+"));
            }
        } finally {
            polling.shutdownNow();
        }
    }

    private synchronized void comando(String[] partes) {
        try {
            boolean aceito = switch (partes[0]) {
                case "E" -> partes.length == 3 && jogo.escolherCartas(token,
                        Integer.parseInt(partes[1]), Integer.parseInt(partes[2]));
                case "P" -> partes.length == 1 && jogo.confirmarLeitura(token);
                case "J" -> partes.length == 2 && jogo.realizarJogada(token, Integer.parseInt(partes[1]));
                case "C" -> partes.length >= 2 && partes.length <= 4 && jogo.usarCarta(token,
                        Carta.valueOf(partes[1]), posicao(partes, 2), posicao(partes, 3));
                case "R" -> partes.length == 1 && solicitarRevanche();
                case "ESTADO", "-1" -> partes.length == 1;
                default -> partes.length == 1 && jogo.realizarJogada(token, Integer.parseInt(partes[0]));
            };
            if (!aceito) System.out.println("Ação recusada.");
            consultar(true);
        } catch (Exception erro) {
            System.err.println("Comando não executado: " + erro.getMessage());
        }
    }

    private boolean solicitarRevanche() throws RemoteException {
        EstadoJogo antes = jogo.obterEstado(token);
        if (antes.fase() != EstadoJogo.Fase.ENCERRADA) return false;
        if (jogo.solicitarReinicio(token)) return true;
        EstadoJogo depois = jogo.obterEstado(token);
        return depois.pediuRevanche() || depois.rodada() > antes.rodada();
    }

    private static int posicao(String[] partes, int indice) {
        return partes.length > indice ? Integer.parseInt(partes[indice]) : -1;
    }

    private synchronized void consultar(boolean forcar) {
        try {
            EstadoJogo estado = jogo.obterEstado(token);
            if (conexaoPerdida) System.out.println("Conexão restabelecida.");
            conexaoPerdida = false;
            String exibicao = descrever(estado);
            boolean urgente = estado.fase() == EstadoJogo.Fase.JOGANDO && estado.restanteMs() <= 3_000;
            String turnoId = estado.rodada() + "/" + (estado.turnos()[1] + estado.turnos()[2]);
            if (urgente && !turnoId.equals(avisoTurno)) {
                avisoTurno = turnoId;
                System.out.print("\007");
            }
            if (forcar || !exibicao.equals(ultimaExibicao)) {
                System.out.println(exibicao);
                ultimaExibicao = exibicao;
            }
        } catch (Exception erro) {
            if (!conexaoPerdida) System.err.println("Conexão perdida. Tentando novamente.");
            conexaoPerdida = true;
        }
    }

    private static String descrever(EstadoJogo estado) {
        StringBuilder texto = new StringBuilder(Apresentacao.status(estado)).append('\n');
        if (estado.fase() == EstadoJogo.Fase.JOGANDO) {
            if (estado.restanteMs() <= 3_000) texto.append("Tempo acabando! ");
            if (!estado.mao().isEmpty()) {
                texto.append("Próxima carta: ").append(estado.mao().getFirst())
                        .append(estado.cartasLiberadas() ? " · disponível na sua vez" : " · falta concluir um turno seu")
                        .append('\n');
            }
            texto.append(Apresentacao.relogio(estado)).append('\n');
        }
        if (estado.fase() == EstadoJogo.Fase.ESCOLHA && !estado.escolheuCartas()) {
            texto.append("Cartas fechadas: ");
            for (int i = 1; i <= estado.quantidadeCartasFechadas(); i++) texto.append('[').append(i).append("] ");
            texto.append('\n');
            texto.append("Habilidades do jogo: ").append(java.util.Arrays.toString(Carta.values())).append('\n');
        }
        if (estado.fase() == EstadoJogo.Fase.ESCOLHA && estado.escolheuCartas()) {
            texto.append(estado.leuCartas() ? "Aguardando o adversário confirmar a leitura."
                    : "Leia a ordem abaixo e digite p quando estiver pronto.").append('\n');
            for (int i = 0; i < estado.mao().size(); i++) {
                Carta carta = estado.mao().get(i);
                texto.append(i + 1).append("ª habilidade: ").append(carta).append(" · ")
                        .append(ClienteJogoGUI.efeitoCarta(carta)).append('\n');
            }
        }
        if (estado.totalJogadores() == 2) {
            texto.append("Sua mão (ordem sorteada): ").append(estado.mao()).append(" | Cartas do adversário: ")
                    .append(estado.cartasAdversarias()).append('\n');
        }
        for (int i = 0; i < 9; i++) {
            texto.append('[').append(i).append(": ").append(Apresentacao.casa(estado, i)).append(']');
            texto.append(i % 3 == 2 ? '\n' : ' ');
        }
        for (var uso : estado.historico()) texto.append(Apresentacao.uso(uso)).append('\n');
        if (estado.fase() == EstadoJogo.Fase.ENCERRADA) {
            texto.append("Pedidos de revanche: ").append(estado.pedidosRevanche()).append('\n');
        }
        return texto.toString().stripTrailing();
    }
}
