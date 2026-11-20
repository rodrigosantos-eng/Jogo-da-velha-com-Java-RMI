package client;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.EstadoJogo.Fase;
import interfaces.IJogo;
import interfaces.Sessao;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.rmi.registry.LocateRegistry;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Cliente Swing com consultas e ações remotas fora da thread de eventos. */
public final class ClienteJogoGUI extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Color COR_PECA_ANTIGA = new Color(255, 224, 125);
    private static final Color COR_LINHA_VENCEDORA = new Color(167, 224, 175);
    private static final String COLOCAR = "Colocar peça";

    private final JButton[] casas = new JButton[9];
    private final JLabel status = new JLabel("Conectando...", SwingConstants.CENTER);
    private final JLabel relogio = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel jogador = new JLabel(" ");
    private final JLabel cartasAdversarias = new JLabel(" ");
    private final JLabel instrucao = new JLabel(" ");
    private final JTextField token = new JTextField(33);
    private final JList<Carta> oferta = new JList<>();
    private final JButton confirmar = new JButton("Confirmar duas cartas");
    private final JPanel selecao = new JPanel(new BorderLayout(8, 4));
    private final JComboBox<Object> modo = new JComboBox<>();
    private final JButton dupla = new JButton("Ativar Jogada dupla");
    private final JButton revanche = new JButton("Solicitar revanche");
    private final JTextArea historico = new JTextArea(3, 36);
    private final Timer polling = new Timer(250, e -> consultar());

    private transient IJogo jogo;
    private Sessao sessao;
    private EstadoJogo estado;
    private transient List<Carta> ofertaAtual = List.of();
    private transient List<Carta> modosAtuais = List.of();
    private boolean ocupado;
    private boolean encerrado;
    private boolean conectado;
    private String avisoTurno = "";
    private String mensagemAcao = "";
    private int origemTroca = -1;

    private ClienteJogoGUI(String host) {
        super("Jogo da Velha — Multiplayer RMI");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));
        JPanel topo = new JPanel(new GridLayout(0, 1, 0, 4));
        topo.add(new JLabel("Servidor: " + host + ":1099"));
        topo.add(jogador);
        JPanel sessaoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        sessaoPanel.add(new JLabel("Token privado:"));
        token.setEditable(false);
        sessaoPanel.add(token);
        topo.add(sessaoPanel);
        topo.add(status);
        topo.add(relogio);
        add(topo, BorderLayout.NORTH);

        JPanel tabuleiro = new JPanel(new GridLayout(3, 3, 6, 6));
        for (int i = 0; i < casas.length; i++) {
            int posicao = i;
            JButton casa = new JButton(Integer.toString(i));
            casa.setPreferredSize(new Dimension(128, 75));
            casa.addActionListener(e -> agirNaCasa(posicao));
            casas[i] = casa;
            tabuleiro.add(casa);
        }
        add(tabuleiro, BorderLayout.CENTER);

        JPanel rodape = new JPanel();
        rodape.setLayout(new BoxLayout(rodape, BoxLayout.Y_AXIS));
        oferta.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        oferta.setVisibleRowCount(4);
        oferta.addListSelectionListener(e -> atualizarControles());
        selecao.add(new JLabel("Sua oferta"), BorderLayout.NORTH);
        selecao.add(new JScrollPane(oferta), BorderLayout.CENTER);
        selecao.add(confirmar, BorderLayout.EAST);
        confirmar.addActionListener(e -> escolher());
        rodape.add(selecao);

        modo.addItem(COLOCAR);
        modo.addActionListener(e -> {
            origemTroca = -1;
            atualizarControles();
        });
        dupla.addActionListener(e -> usarCarta(Carta.JOGADA_DUPLA, -1, -1));
        revanche.addActionListener(e -> acao(() -> jogo.solicitarReinicio(sessao.token()), true));
        JPanel comandos = new JPanel(new FlowLayout(FlowLayout.LEFT));
        comandos.add(modo);
        comandos.add(dupla);
        comandos.add(revanche);
        rodape.add(comandos);
        rodape.add(instrucao);
        rodape.add(cartasAdversarias);
        historico.setEditable(false);
        rodape.add(new JScrollPane(historico));
        add(rodape, BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                encerrado = true;
                polling.stop();
            }
        });
        selecao.setVisible(false);
        atualizarControles();
        pack();
        setMinimumSize(new Dimension(520, 590));
        setLocationByPlatform(true);
    }

    private void conectar(String host, String nome, String reconexao) {
        remoto(() -> {
            jogo = (IJogo) LocateRegistry.getRegistry(host, 1099).lookup("JogoService");
            return jogo.conectar(nome, reconexao);
        }, dados -> {
            sessao = dados;
            jogador.setText("Você joga com " + Apresentacao.jogador(sessao.jogadorId()));
            token.setText(sessao.token());
            polling.start();
            consultar();
        });
    }

    private void consultar() {
        if (sessao != null) remoto(() -> jogo.obterEstado(sessao.token()), this::mostrar);
    }

    private void mostrar(EstadoJogo novo) {
        boolean novaRodada = estado == null || novo.rodada() != estado.rodada();
        if (novaRodada || novo.turno() != estado.turno()
                || !Arrays.equals(novo.turnos(), estado.turnos())) {
            origemTroca = -1;
            modo.setSelectedItem(COLOCAR);
        }
        estado = novo;
        conectado = true;
        if (novaRodada || !ofertaAtual.equals(novo.oferta())) {
            ofertaAtual = novo.oferta();
            oferta.setListData(ofertaAtual.toArray(Carta[]::new));
        }
        List<Carta> novosModos = novo.mao().stream().filter(carta -> carta != Carta.JOGADA_DUPLA).toList();
        if (!modosAtuais.equals(novosModos)) {
            Object anterior = modo.getSelectedItem();
            modosAtuais = novosModos;
            modo.setModel(new DefaultComboBoxModel<>());
            modo.addItem(COLOCAR);
            modosAtuais.forEach(modo::addItem);
            if (modosAtuais.contains(anterior)) modo.setSelectedItem(anterior);
        }
        cartasAdversarias.setText(novo.totalJogadores() < 2 ? " "
                : "Sua mão: " + novo.mao() + " | Cartas do adversário: " + novo.cartasAdversarias());
        String texto = String.join("\n", novo.historico().stream().map(Apresentacao::uso).toList());
        if (!historico.getText().equals(texto)) {
            historico.setText(texto);
            historico.setCaretPosition(texto.length());
        }

        boolean urgente = novo.fase() == Fase.JOGANDO && novo.restanteMs() <= 3_000;
        relogio.setText(novo.fase() == Fase.JOGANDO ? Apresentacao.relogio(novo) : " ");
        relogio.setForeground(urgente ? new Color(175, 25, 25) : Color.DARK_GRAY);
        String turnoId = novo.rodada() + "/" + (novo.turnos()[1] + novo.turnos()[2]);
        if (urgente && !turnoId.equals(avisoTurno)) {
            avisoTurno = turnoId;
            Toolkit.getDefaultToolkit().beep();
        }
    }

    private void escolher() {
        List<Carta> cartas = oferta.getSelectedValuesList();
        if (cartas.size() == 2) {
            acao(() -> jogo.escolherCartas(sessao.token(), cartas.get(0), cartas.get(1)), false);
        }
    }

    private void agirNaCasa(int casa) {
        if (!podeAgirNaCasa(casa)) return;
        Carta carta = selecionada();
        if (carta == null) {
            acao(() -> jogo.realizarJogada(sessao.token(), casa), false);
        } else if (carta == Carta.TROCA && origemTroca < 0) {
            origemTroca = casa;
            atualizarControles();
        } else {
            int origem = carta == Carta.TROCA ? origemTroca : casa;
            int destino = carta == Carta.TROCA ? casa : -1;
            origemTroca = -1;
            usarCarta(carta, origem, destino);
        }
    }

    private void usarCarta(Carta carta, int origem, int destino) {
        acao(() -> jogo.usarCarta(sessao.token(), carta, origem, destino), false);
    }

    private void acao(Callable<Boolean> tarefa, boolean pedidoRevanche) {
        remoto(tarefa, aceito -> {
            mensagemAcao = aceito || pedidoRevanche ? "" : "Ação recusada pelo servidor.";
            consultar();
        });
    }

    private <T> void remoto(Callable<T> tarefa, Consumer<T> conclusao) {
        if (ocupado || encerrado) return;
        ocupado = true;
        atualizarControles();
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception {
                return tarefa.call();
            }

            @Override protected void done() {
                ocupado = false;
                if (encerrado) return;
                try {
                    conclusao.accept(get());
                } catch (InterruptedException erro) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException erro) {
                    conectado = false;
                    if (sessao == null) mensagemAcao = "Falha ao entrar: " + erro.getCause().getMessage();
                } finally {
                    atualizarControles();
                }
            }
        }.execute();
    }

    private void atualizarControles() {
        boolean escolhendo = estado != null && estado.fase() == Fase.ESCOLHA && !estado.escolheuCartas();
        boolean terminou = estado != null && estado.fase() == Fase.ENCERRADA;
        selecao.setVisible(escolhendo);
        confirmar.setEnabled(escolhendo && conectado && !ocupado && oferta.getSelectedIndices().length == 2);
        boolean podeUsarCartas = minhaVez() && estado.cartasLiberadas() && !estado.duplaAtiva();
        modo.setEnabled(podeUsarCartas && !modosAtuais.isEmpty());
        dupla.setEnabled(podeUsarCartas && estado.mao().contains(Carta.JOGADA_DUPLA));
        revanche.setEnabled(terminou && conectado && !ocupado && !estado.pediuRevanche());
        revanche.setText(terminou && estado.pediuRevanche() ? "Pedido enviado" : "Solicitar revanche");
        if (estado != null) {
            String situacao = Apresentacao.status(estado);
            if (terminou && estado.pedidosRevanche() > 0) {
                situacao += estado.pediuRevanche() ? " · aguardando revanche" : " · adversário pediu revanche";
            }
            status.setText(conectado ? situacao : "Conexão perdida. Tentando novamente...");
        } else if (!mensagemAcao.isEmpty()) {
            status.setText(mensagemAcao);
        }
        if (selecionada() == Carta.TROCA && minhaVez()) {
            instrucao.setText(origemTroca < 0 ? "Troca: escolha sua peça." : "Troca: escolha a peça adversária.");
        } else {
            instrucao.setText(mensagemAcao.isEmpty() ? " " : mensagemAcao);
        }
        for (int i = 0; i < casas.length; i++) {
            if (estado != null) {
                casas[i].setText(i + " · " + Apresentacao.casa(estado, i));
                int casa = i;
                boolean linhaVencedora = Arrays.stream(estado.linhaVencedora()).anyMatch(posicao -> posicao == casa);
                Color fundo = estado.idades()[i] == 1 ? COR_PECA_ANTIGA : Color.WHITE;
                casas[i].setBackground(linhaVencedora ? COR_LINHA_VENCEDORA : fundo);
                casas[i].setToolTipText(Apresentacao.casa(estado, i));
            }
            casas[i].setEnabled(podeAgirNaCasa(i));
        }
    }

    private Carta selecionada() {
        if (estado != null && estado.cartasLiberadas() && !estado.duplaAtiva()
                && modo.getSelectedItem() instanceof Carta carta && estado.mao().contains(carta)) return carta;
        return null;
    }

    private boolean minhaVez() {
        return conectado && !ocupado && estado != null && estado.fase() == Fase.JOGANDO
                && estado.turno() == estado.jogadorId();
    }

    private boolean podeAgirNaCasa(int casa) {
        if (!minhaVez()) return false;
        char marca = estado.tabuleiro()[casa];
        char minhaMarca = estado.jogadorId() == 1 ? 'X' : 'O';
        Carta carta = selecionada();
        if (carta == null) return marca == '-' && estado.bloqueios()[casa] != estado.jogadorId();
        boolean minha = marca == minhaMarca;
        boolean adversaria = marca != '-' && !minha;
        boolean semEscudo = estado.escudos()[casa] == 0;
        return switch (carta) {
            case REMOVER -> adversaria && semEscudo;
            case BLOQUEIO -> marca == '-' && estado.bloqueios()[casa] == 0;
            case ESCUDO -> minha;
            case TROCA -> semEscudo && (origemTroca < 0 ? minha : adversaria);
            case JOGADA_DUPLA -> false;
        };
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            String host = args.length > 0 ? args[0] : "localhost";
            String reconexao = args.length > 1 && !args[1].isBlank() ? args[1] : null;
            String nome = null;
            if (reconexao == null) {
                nome = JOptionPane.showInputDialog(null, "Seu nome:", "Entrar no Jogo da Velha",
                        JOptionPane.QUESTION_MESSAGE);
                if (nome == null || nome.isBlank()) return;
            }
            ClienteJogoGUI janela = new ClienteJogoGUI(host);
            janela.setVisible(true);
            janela.conectar(host, nome, reconexao);
        });
    }
}
