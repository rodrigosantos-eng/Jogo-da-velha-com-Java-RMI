package client;

import interfaces.IJogo;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

/** Cliente gráfico do Jogo da Velha, conectado ao servidor por Java RMI. */
public class ClienteJogoGUI extends JFrame {
    private static final Color COR_X = new Color(35, 92, 160);
    private static final Color COR_O = new Color(190, 70, 58);
    private static final Color COR_VITORIA = new Color(167, 224, 175);

    private final String host;
    private final JButton[] casas = new JButton[9];
    private final JLabel jogadorLabel = new JLabel("Conectando ao servidor...");
    private final JLabel statusLabel = new JLabel("Conectando...", SwingConstants.CENTER);
    private final Timer polling;
    private IJogo jogo;
    private int meuId;
    private int turnoAtual;
    private int totalJogadores;
    private int pedidosReinicio;
    private boolean pediuReinicio;
    private final JButton reinicioButton = new JButton("Solicitar revanche");
    private char[] tabuleiro = "---------".toCharArray();
    private int[] linhaVencedora;
    private boolean ocupado;
    private boolean encerrado;
    private boolean partidaEncerrada;

    private ClienteJogoGUI(String host) {
        super("Jogo da Velha — Multiplayer RMI");
        this.host = host;
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLayout(new BorderLayout(12, 12));
        JPanel topo = new JPanel(new BorderLayout(8, 8));
        jogadorLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
        topo.add(jogadorLabel, BorderLayout.WEST);
        JLabel servidorLabel = new JLabel("Servidor: " + host + ":1099");
        servidorLabel.setForeground(Color.DARK_GRAY);
        topo.add(servidorLabel, BorderLayout.EAST);
        topo.setBorder(BorderFactory.createEmptyBorder(16, 16, 0, 16));
        add(topo, BorderLayout.NORTH);

        JPanel tabuleiroPanel = new JPanel(new GridLayout(3, 3, 7, 7));
        tabuleiroPanel.setBackground(new Color(225, 230, 236));
        tabuleiroPanel.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
        for (int i = 0; i < casas.length; i++) {
            final int posicao = i;
            JButton botao = new JButton("");
            botao.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 56));
            botao.setFocusPainted(false);
            botao.setBackground(Color.WHITE);
            botao.setPreferredSize(new Dimension(110, 100));
            botao.addActionListener(e -> jogar(posicao));
            casas[i] = botao;
            tabuleiroPanel.add(botao);
        }
        add(tabuleiroPanel, BorderLayout.CENTER);
        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 10, 14, 10));
        JPanel rodape = new JPanel(new BorderLayout(8, 8));
        rodape.add(statusLabel, BorderLayout.CENTER);
        reinicioButton.setEnabled(false);
        reinicioButton.addActionListener(e -> solicitarReinicio());
        rodape.add(reinicioButton, BorderLayout.SOUTH);
        rodape.setBorder(BorderFactory.createEmptyBorder(0, 10, 12, 10));
        add(rodape, BorderLayout.SOUTH);

        polling = new Timer(1000, e -> consultarEstado());
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                encerrado = true;
                polling.stop();
                dispose();
            }
        });
        pack();
        setMinimumSize(new Dimension(420, 480));
        setLocationRelativeTo(null);
        atualizarTabuleiro();
    }

    private void conectar(String nome) {
        executarRemoto(() -> {
            Registry registry = LocateRegistry.getRegistry(host, 1099);
            IJogo servico = (IJogo) registry.lookup("JogoService");
            int id = servico.registrarJogador(nome);
            if (id == -1) throw new PartidaCheiaException();
            return new Conexao(servico, id);
        }, conexao -> {
            Conexao dadosConexao = (Conexao) conexao;
            jogo = dadosConexao.servico;
            meuId = dadosConexao.id;
            jogadorLabel.setText("Você é Jogador " + meuId + " (" + (meuId == 1 ? "X" : "O") + ")");
            polling.start();
            consultarEstado();
        }, "Não foi possível conectar ao servidor. Confira se ele está ativo e tente novamente.");
    }

    private void consultarEstado() {
        if (encerrado || jogo == null || ocupado) return;
        executarRemoto(() -> interpretarEstado(jogo.obterEstadoJogo()), estado -> {
            Estado dadosEstado = (Estado) estado;
            tabuleiro = dadosEstado.tabuleiro;
            turnoAtual = dadosEstado.turno;
            totalJogadores = dadosEstado.totalJogadores;
            pedidosReinicio = dadosEstado.pedidosReinicio;
            linhaVencedora = encontrarVitoria(tabuleiro);
            if (linhaVencedora != null) {
                partidaEncerrada = true;
                int vencedor = tabuleiro[linhaVencedora[0]] == 'X' ? 1 : 2;
                atualizarStatusFim(vencedor == meuId ? "Você venceu!" : "Você perdeu");
            } else if (tabuleiroCheio(tabuleiro)) {
                partidaEncerrada = true;
                atualizarStatusFim("Empate");
            } else {
                partidaEncerrada = false;
                linhaVencedora = null;
                if (pedidosReinicio == 0) pediuReinicio = false;
                reinicioButton.setEnabled(false);
                reinicioButton.setText("Solicitar revanche");
                if (totalJogadores < 2) {
                    statusLabel.setText("Aguardando outro jogador");
                } else {
                    statusLabel.setText(turnoAtual == meuId ? "Sua vez" : "Vez do adversário");
                }
            }
            atualizarTabuleiro();
        }, "Conexão perdida ao consultar o jogo. Verifique o servidor.");
    }

    private void atualizarStatusFim(String resultado) {
        if (pedidosReinicio > 0) {
            statusLabel.setText(pediuReinicio
                    ? "Pedido de revanche enviado; aguardando o adversário"
                    : "O adversário pediu revanche; aceite para reiniciar");
        } else {
            statusLabel.setText(resultado);
        }
        reinicioButton.setText(pediuReinicio ? "Pedido enviado" : "Solicitar revanche");
        reinicioButton.setEnabled(!ocupado && !pediuReinicio);
    }

    private void solicitarReinicio() {
        if (ocupado || !partidaEncerrada || pediuReinicio) return;
        executarRemoto(() -> jogo.solicitarReinicio(meuId), resultado -> {
            pediuReinicio = true;
            boolean reiniciou = ((Boolean) resultado).booleanValue();
            if (reiniciou) pediuReinicio = false;
            consultarEstado();
        }, "Não foi possível solicitar a revanche. Verifique a conexão com o servidor.");
    }

    private void jogar(int posicao) {
        if (ocupado || partidaEncerrada || turnoAtual != meuId || tabuleiro[posicao] != '-') return;
        executarRemoto(() -> jogo.realizarJogada(meuId, posicao), sucesso -> {
            if (!((Boolean) sucesso).booleanValue()) statusLabel.setText("Jogada inválida ou fora do seu turno");
            consultarEstado();
        }, "Não foi possível enviar a jogada. Verifique a conexão com o servidor.");
    }

    private void executarRemoto(TarefaRemota tarefa, Conclusao conclusao, String mensagemErro) {
        if (ocupado || encerrado) return;
        ocupado = true;
        atualizarTabuleiro();
        new SwingWorker<Object, Void>() {
            @Override protected Object doInBackground() throws Exception { return tarefa.executar(); }
            @Override protected void done() {
                ocupado = false;
                try {
                    conclusao.concluir(get());
                } catch (Exception ex) {
                    Throwable causa = ex.getCause();
                    if (causa instanceof PartidaCheiaException) {
                        polling.stop();
                        statusLabel.setText("Partida cheia");
                        JOptionPane.showMessageDialog(ClienteJogoGUI.this,
                                "A partida já tem dois jogadores.", "Partida cheia", JOptionPane.INFORMATION_MESSAGE);
                        dispose();
                        encerrado = true;
                    } else {
                        polling.stop();
                        statusLabel.setText("Sem conexão com o servidor");
                        JOptionPane.showMessageDialog(ClienteJogoGUI.this,
                                mensagemErro + (causa == null ? "" : "\nDetalhes: " + causa.getMessage()),
                                "Problema de conexão", JOptionPane.ERROR_MESSAGE);
                    }
                } finally {
                    atualizarTabuleiro();
                }
            }
        }.execute();
    }

    private void atualizarTabuleiro() {
        for (int i = 0; i < casas.length; i++) {
            char marca = tabuleiro[i];
            JButton botao = casas[i];
            botao.setText(marca == '-' ? "" : String.valueOf(marca));
            botao.setForeground(marca == 'X' ? COR_X : COR_O);
            botao.setBackground(Color.WHITE);
            botao.setBorder(BorderFactory.createLineBorder(new Color(190, 198, 208), 1));
            if (linhaVencedora != null && contem(linhaVencedora, i)) {
                botao.setBackground(COR_VITORIA);
                botao.setBorder(BorderFactory.createLineBorder(new Color(65, 145, 76), 3));
            }
            botao.setEnabled(!ocupado && !partidaEncerrada && totalJogadores == 2 && turnoAtual == meuId && marca == '-');
        }
    }

    private static Estado interpretarEstado(String resposta) throws RemoteException {
        if (resposta == null) throw new RemoteException("O servidor retornou um estado vazio.");
        java.util.regex.Matcher jogadores = java.util.regex.Pattern.compile("Jogadores conectados:\\s*(\\d+)").matcher(resposta);
        if (!jogadores.find()) throw new RemoteException("O servidor não informou quantos jogadores estão conectados.");
        int totalJogadores = Integer.parseInt(jogadores.group(1));
        java.util.regex.Matcher pedidos = java.util.regex.Pattern.compile("Pedidos de revanche:\\s*(\\d+)").matcher(resposta);
        if (!pedidos.find()) throw new RemoteException("O servidor não informou os pedidos de revanche.");
        int pedidosReinicio = Integer.parseInt(pedidos.group(1));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("Turno do jogador:\\s*(\\d+)").matcher(resposta);
        if (!m.find()) throw new RemoteException("Formato de estado inesperado: " + resposta);
        int turno = Integer.parseInt(m.group(1));
        String marcas = resposta.replaceAll("(?s).*Turno do jogador:\\s*\\d+", "").replaceAll("[^XO-]", "");
        if (marcas.length() != 9) throw new RemoteException("O tabuleiro recebido está incompleto.");
        return new Estado(marcas.toCharArray(), turno, totalJogadores, pedidosReinicio);
    }

    private static int[] encontrarVitoria(char[] b) {
        int[][] linhas = {{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
        for (int[] linha : linhas) if (b[linha[0]] != '-' && b[linha[0]] == b[linha[1]] && b[linha[1]] == b[linha[2]]) return linha;
        return null;
    }
    private static boolean tabuleiroCheio(char[] b) {
        for (char c : b) if (c == '-') return false;
        return true;
    }
    private static boolean contem(int[] valores, int alvo) {
        for (int valor : valores) if (valor == alvo) return true;
        return false;
    }

    private interface TarefaRemota { Object executar() throws Exception; }
    private interface Conclusao { void concluir(Object resultado) throws Exception; }
    private static final class Estado {
        final char[] tabuleiro;
        final int turno;
        final int totalJogadores;
        final int pedidosReinicio;
        Estado(char[] tabuleiro, int turno, int totalJogadores, int pedidosReinicio) {
            this.tabuleiro = tabuleiro;
            this.turno = turno;
            this.totalJogadores = totalJogadores;
            this.pedidosReinicio = pedidosReinicio;
        }
    }
    private static final class Conexao {
        final IJogo servico; final int id;
        Conexao(IJogo servico, int id) { this.servico = servico; this.id = id; }
    }
    private static final class PartidaCheiaException extends Exception { private static final long serialVersionUID = 1L; }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            String host = args.length > 0 ? args[0] : "localhost";
            ClienteJogoGUI janela = new ClienteJogoGUI(host);
            String nome = JOptionPane.showInputDialog(janela, "Seu nome:", "Entrar no Jogo da Velha", JOptionPane.QUESTION_MESSAGE);
            if (nome == null || nome.trim().isEmpty()) { janela.dispose(); return; }
            janela.setVisible(true);
            janela.conectar(nome.trim());
        });
    }
}
