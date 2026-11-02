package interfaces;
import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Define quais métodos o cliente pode invocar remotamente
 * IJogo
 */
public interface IJogo extends Remote{

    //Registra um novo jogador e retorna seu ID
    int registrarJogador(String nome) throws RemoteException;

    //Executa uma jogada retorna true se for válida
    boolean realizarJogada(int jogadorId, int posicao) throws RemoteException;

    //Consulta o estado do jogo (tabuleuro e turno)
    String obterEstadoJogo() throws RemoteException;

    // Registra o pedido de revanche; reinicia quando ambos aceitarem
    boolean solicitarReinicio(int jogadorId) throws RemoteException;
}
