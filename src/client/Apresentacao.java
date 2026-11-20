package client;

import interfaces.EstadoJogo;
import interfaces.EstadoJogo.UsoCarta;

final class Apresentacao {
    private Apresentacao() {}

    static String jogador(int id) {
        return id == 1 ? "X" : "O";
    }

    static String status(EstadoJogo estado) {
        return switch (estado.fase()) {
            case ESPERA -> "Aguardando outro jogador";
            case ESCOLHA -> estado.escolheuCartas() ? "Aguardando a escolha do adversário" : "Escolha duas cartas";
            case JOGANDO -> (estado.turno() == estado.jogadorId() ? "Sua vez" : "Vez do adversário")
                    + (estado.duplaAtiva() ? " · colocações restantes: " + estado.colocacoesRestantes()
                    : estado.cartasLiberadas() ? "" : " · cartas após a abertura");
            case ENCERRADA -> resultado(estado);
        };
    }

    private static String resultado(EstadoJogo estado) {
        return switch (estado.resultado()) {
            case LINHA -> ganhou(estado);
            case ABANDONO -> ganhou(estado) + " por abandono";
            case EMPATE_LINHAS -> "Empate por linhas simultâneas";
            case LIMITE_TURNOS -> "Empate por limite de turnos";
            case ABANDONO_MUTUO -> "Empate por abandono mútuo";
            case SEM_RESULTADO -> "";
        };
    }

    private static String ganhou(EstadoJogo estado) {
        return estado.vencedor() == estado.jogadorId() ? "Você venceu" : "Você perdeu";
    }

    static String relogio(EstadoJogo estado) {
        if (estado.fase() != EstadoJogo.Fase.JOGANDO) return "";
        return "Turno de " + jogador(estado.turno()) + " · " + segundos(estado.restanteMs())
                + " s | Reserva X: " + segundos(estado.reservasMs()[1])
                + " s · O: " + segundos(estado.reservasMs()[2]) + " s";
    }

    static long segundos(long ms) {
        return (ms + 999) / 1000;
    }

    static String casa(EstadoJogo estado, int posicao) {
        String marca = String.valueOf(estado.tabuleiro()[posicao]);
        if (estado.idades()[posicao] > 0) marca += " · " + estado.idades()[posicao];
        if (estado.escudos()[posicao] > 0) marca += " · Escudo " + estado.escudos()[posicao];
        if (estado.bloqueios()[posicao] > 0) marca += " · Bloqueio " + jogador(estado.bloqueios()[posicao]);
        return marca;
    }

    static String uso(UsoCarta uso) {
        String alvos = uso.origem() < 0 ? "" : " em " + uso.origem();
        if (uso.destino() >= 0) alvos += " e " + uso.destino();
        return jogador(uso.jogadorId()) + " usou " + uso.carta() + alvos;
    }
}
