package server;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * O ponto de entrada da aplicação servidora. Colocando a infraestrutura no ar e publica a referência remota
 * ServidorJogo
 */
public class ServidorJogo {
    public static void main(String[] args) {
        try {
            
            //Inicializa o RMI registry na porta padrão 1099
            Registry registry = LocateRegistry.createRegistry(1099);

            JogoServant jogo = new JogoServant();

            registry.rebind("JogoService", jogo);

            System.out.println("--- Servidor do Jogo RMI rodando com sucesso ---");

        } catch (Exception e) {
            System.err.println("Erro no Servidor: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
