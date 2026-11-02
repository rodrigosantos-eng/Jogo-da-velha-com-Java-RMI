package server;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.Arrays;

import interfaces.IJogo;

/** Servente que mantém e sincroniza o estado da partida. */
public class JogoServant extends UnicastRemoteObject implements IJogo {
    private final char[] tabuleiro = new char[25];
    private final boolean[] pedidosReinicio = new boolean[3];
    private int totalJogadores = 0;
    private int turnoAtual = 1; // Jogador 1 começa

    public JogoServant() throws RemoteException {
        super(1100);
        Arrays.fill(tabuleiro, '-');
    }

    @Override
    public synchronized int registrarJogador(String nome) throws RemoteException {
        if (totalJogadores < 2) {
            totalJogadores++;
            System.out.println("Jogador " + totalJogadores + " registrado: " + nome);
            return totalJogadores;
        }
        return -1; // Jogo cheio
    }

    @Override
    public synchronized boolean realizarJogada(int jogadorId, int posicao) throws RemoteException {
        if (totalJogadores < 2 || jogoEncerrado() || jogadorId != turnoAtual
                || posicao < 0 || posicao >= 9 || tabuleiro[posicao] != '-') {
            return false;
        }

        tabuleiro[posicao] = (jogadorId == 1) ? 'X' : 'O';
        turnoAtual = (turnoAtual == 1) ? 2 : 1;
        return true;
    }

    @Override
    public synchronized boolean solicitarReinicio(int jogadorId) throws RemoteException {
        if (jogadorId < 1 || jogadorId > 2 || totalJogadores < 2 || !jogoEncerrado()) {
            return false;
        }

        pedidosReinicio[jogadorId] = true;
        if (pedidosReinicio[1] && pedidosReinicio[2]) {
            Arrays.fill(tabuleiro, '-');
            Arrays.fill(pedidosReinicio, false);
            turnoAtual = 1;
            return true;
        }
        return false;
    }

    @Override
    public synchronized String obterEstadoJogo() throws RemoteException {
        StringBuilder sb = new StringBuilder();
        sb.append("\nJogadores conectados: ").append(totalJogadores).append("\n");
        sb.append("Turno do jogador: ").append(turnoAtual).append("\n");
        sb.append("Pedidos de revanche: ")
                .append((pedidosReinicio[1] ? 1 : 0) + (pedidosReinicio[2] ? 1 : 0)).append("\n");
        for (int i = 0; i < 9; i++) {
            sb.append(tabuleiro[i]).append(' ');
            if ((i + 1) % 3 == 0) sb.append('\n');
        }
        return sb.toString();
    }

    private boolean jogoEncerrado() {
        int[][] linhas = {{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
        for (int[] linha : linhas) {
            char marca = tabuleiro[linha[0]];
            if (marca != '-' && marca == tabuleiro[linha[1]] && marca == tabuleiro[linha[2]]) return true;
        }
        for (int i = 0; i < 9; i++) if (tabuleiro[i] == '-') return false;
        return true;
    }
}
