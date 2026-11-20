package server;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.IJogo;
import interfaces.Sessao;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.random.RandomGenerator;

public class JogoServant extends UnicastRemoteObject implements IJogo, AutoCloseable {
    private static final long serialVersionUID = 1L;
    private final transient Partida partida;
    private final transient ScheduledExecutorService scheduler;

    public JogoServant() throws RemoteException {
        this(1100, new Partida(() -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime()),
                RandomGenerator.getDefault()));
    }

    JogoServant(int porta, LongSupplier relogio, RandomGenerator sorteio) throws RemoteException {
        this(porta, new Partida(relogio, sorteio));
    }

    private JogoServant(int porta, Partida partida) throws RemoteException {
        super(porta);
        this.partida = partida;
        scheduler = Executors.newSingleThreadScheduledExecutor(tarefa -> {
            Thread thread = new Thread(tarefa, "relogio-partida");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleAtFixedRate(this::atualizar, 100, 100, TimeUnit.MILLISECONDS);
    }

    private synchronized void atualizar() {
        partida.atualizar();
    }

    @Override public synchronized Sessao conectar(String nome, String token) {
        return partida.conectar(nome, token);
    }

    @Override public synchronized EstadoJogo obterEstado(String token) {
        return partida.obterEstado(token);
    }

    @Override public synchronized boolean escolherCartas(String token, int primeira, int segunda) {
        return partida.escolherCartas(token, primeira, segunda);
    }

    @Override public synchronized boolean confirmarLeitura(String token) {
        return partida.confirmarLeitura(token);
    }

    @Override public synchronized boolean realizarJogada(String token, int posicao) {
        return partida.realizarJogada(token, posicao);
    }

    @Override public synchronized boolean usarCarta(String token, Carta carta, int origem, int destino) {
        return partida.usarCarta(token, carta, origem, destino);
    }

    @Override public synchronized boolean solicitarReinicio(String token) {
        return partida.solicitarReinicio(token);
    }

    @Override public synchronized void close() {
        scheduler.shutdownNow();
        try {
            UnicastRemoteObject.unexportObject(this, true);
        } catch (java.rmi.NoSuchObjectException encerrado) {
            // O servente já foi fechado.
        }
    }
}
