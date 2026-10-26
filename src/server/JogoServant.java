package server;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.Arrays;

import interfaces.IJogo;

/**
 * O servente é o componente do lado do servidor que contém o estado real da aplicação e a lógica das regras de negócio do jogo
 * JogoServant
 */
public class JogoServant extends UnicastRemoteObject implements IJogo {
    private final char[] tabuleiro = new char[25];
    private int totalJogadores = 0;
    private int turnoAtual = 1; //Jogador 1 começa
    
    public JogoServant() throws RemoteException {
        super();
        Arrays.fill(tabuleiro, '-');
    }

    @Override
    public synchronized int registrarJogador(String nome) throws RemoteException {
        if(totalJogadores < 2){
            totalJogadores++;
            System.out.println("Jogador " + totalJogadores + " registrado: " + nome);
            return totalJogadores;
        }
        return -1; //Jogo cheio
    }

    @Override
    public synchronized boolean realizarJogada(int jogadorId, int posicao) throws RemoteException {
        if(totalJogadores < 2 || jogadorId != turnoAtual || posicao < 0 || posicao >= 9 || tabuleiro[posicao] != '-'){
            return false; //Jogada inválida
        }

        tabuleiro[posicao] = (jogadorId == 1) ? 'X' : 'O';
        turnoAtual = (turnoAtual == 1) ? 2 : 1; //Alterna o turno
        return true;
    }

    @Override
    public synchronized String obterEstadoJogo() throws RemoteException {
        StringBuilder sb = new StringBuilder();
        sb.append("\nJogadores conectados: ").append(totalJogadores).append("\n");
        sb.append("Turno do jogador: ").append(turnoAtual).append("\n");
        for (int i = 0; i < 9; i++) {
            sb.append(tabuleiro[i]).append(" ");
            if((i+ 1) % 3 == 0) sb.append("\n");
        }

        return sb.toString();
    }
}
