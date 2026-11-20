package client;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.EstadoJogo.UsoCarta;

import java.util.Arrays;

/** Guarda os dados necessários para animar apenas transições conhecidas. */
record EfeitoHabilidade(UsoCarta uso, char pecaOrigem, char pecaDestino, EstadoJogo depois) {
    static EfeitoHabilidade acompanhar(UsoCarta uso, EstadoJogo anterior, EstadoJogo novo) {
        char origem = '-';
        char destino = '-';
        if (anterior != null && anterior.rodada() == novo.rodada()
                && anterior.historico().size() + 1 == novo.historico().size()
                && anterior.turno() == uso.jogadorId()) {
            int id = uso.jogadorId();
            int outro = 3 - id;
            int esperados = uso.carta() == Carta.JOGADA_DUPLA ? 0 : 1;
            if (novo.turnos()[id] - anterior.turnos()[id] == esperados
                    && novo.turnos()[outro] == anterior.turnos()[outro]) {
                if (!movimentaPeca(uso.carta())) return new EfeitoHabilidade(uso, origem, destino, novo);
                char[] tabuleiro = anterior.tabuleiro().clone();
                origem = tabuleiro[uso.origem()];
                if (uso.destino() >= 0) {
                    destino = tabuleiro[uso.destino()];
                    tabuleiro[uso.destino()] = origem;
                }
                tabuleiro[uso.origem()] = destino;
                if (origem != '-' && Arrays.equals(tabuleiro, novo.tabuleiro())) {
                    return new EfeitoHabilidade(uso, origem, destino, novo);
                }
            }
        }
        return new EfeitoHabilidade(uso, '-', '-', null);
    }

    boolean corresponde(EstadoJogo atual) {
        return depois != null && atual.rodada() == depois.rodada()
                && atual.historico().size() == depois.historico().size()
                && Arrays.equals(atual.turnos(), depois.turnos())
                && Arrays.equals(atual.tabuleiro(), depois.tabuleiro());
    }

    boolean desloca() {
        return uso.carta() == Carta.RECUO || uso.carta() == Carta.TROCA;
    }

    private static boolean movimentaPeca(Carta carta) {
        return carta == Carta.REMOVER || carta == Carta.RECUO || carta == Carta.TROCA;
    }
}
