package interfaces;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface IJogo extends Remote {
    Sessao conectar(String nome, String tokenReconexao) throws RemoteException;
    EstadoJogo obterEstado(String token) throws RemoteException;
    boolean escolherCartas(String token, int primeira, int segunda) throws RemoteException;
    boolean confirmarLeitura(String token) throws RemoteException;
    boolean realizarJogada(String token, int posicao) throws RemoteException;
    boolean usarCarta(String token, Carta carta, int origem, int destino) throws RemoteException;
    boolean solicitarReinicio(String token) throws RemoteException;
}
