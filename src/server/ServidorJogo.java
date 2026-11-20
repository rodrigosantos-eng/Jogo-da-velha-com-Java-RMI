package server;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;

public final class ServidorJogo {
    public static void main(String[] args) throws RemoteException {
        var registry = LocateRegistry.createRegistry(1099);
        JogoServant jogo = null;
        try {
            jogo = new JogoServant();
            registry.rebind("JogoService", jogo);
        } catch (RemoteException erro) {
            if (jogo != null) jogo.close();
            UnicastRemoteObject.unexportObject(registry, true);
            throw erro;
        }
        System.out.println("--- Servidor do Jogo RMI rodando com sucesso ---");
    }
}
