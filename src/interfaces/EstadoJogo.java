package interfaces;

import java.io.Serializable;
import java.util.List;

/** Snapshot independente, filtrado para o jogador solicitante. */
public record EstadoJogo(
        Fase fase, Resultado resultado, int jogadorId, int totalJogadores,
        int turno, int vencedor, int rodada, int colocacoesRestantes,
        char[] tabuleiro, int[] idades, int[] escudos, int[] bloqueios, int[] linhaVencedora,
        int[] turnos, long[] reservasMs, long restanteMs, boolean cartasLiberadas, boolean duplaAtiva,
        boolean escolheuCartas, boolean leuCartas, boolean pediuRevanche, int pedidosRevanche,
        int quantidadeCartasFechadas, List<Carta> mao, int cartasAdversarias,
        List<UsoCarta> historico, List<PerfilJogador> jogadores) implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Fase { ESPERA, ESCOLHA, JOGANDO, ENCERRADA }

    public enum Resultado { SEM_RESULTADO, LINHA, EMPATE_LINHAS, LIMITE_TURNOS, ABANDONO, ABANDONO_MUTUO }

    public record PerfilJogador(String nome, int colocacoes, int pecas, boolean pronto, boolean leuCartas, int cargaCarta) implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    public record UsoCarta(int jogadorId, Carta carta, int origem, int destino) implements Serializable {
        private static final long serialVersionUID = 1L;
    }
}
