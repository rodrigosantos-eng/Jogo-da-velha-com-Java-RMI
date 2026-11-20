package client;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.EstadoJogo.Fase;
import interfaces.IJogo;
import interfaces.Sessao;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.rmi.registry.LocateRegistry;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import static client.EstiloJogo.*;

/** Cliente Swing com consultas e ações remotas fora da thread de eventos. */
public final class ClienteJogoGUI extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final String VAZIO = " ";

    private final CasaJogo[] casas = new CasaJogo[9];
    private final JLabel status = rotulo("Conectando…", 24, Font.BOLD, TEXTO);
    private final JLabel instrucao = rotulo(VAZIO, 13, Font.PLAIN, SECUNDARIO);
    private final FaixaPartida faixaPartida = new FaixaPartida();
    private final JScrollPane janela;
    private final JLabel[] nomes = {
        rotulo(VAZIO, 14, Font.BOLD, X), rotulo(VAZIO, 14, Font.BOLD, O)
    };
    private final JLabel[] detalhes = {
        rotulo(VAZIO, 12, Font.PLAIN, SECUNDARIO), rotulo(VAZIO, 12, Font.PLAIN, SECUNDARIO)
    };
    private final JLabel jogador = rotulo("Conectando", 13, Font.BOLD, SECUNDARIO);
    private final JLabel rodada = rotulo(VAZIO, 13, Font.PLAIN, SECUNDARIO);
    private final JLabel tituloCartas = rotulo("Cartas", 20, Font.BOLD, TEXTO);
    private final ProgressoCartas progressoCartas = new ProgressoCartas();
    private final JLabel dicaCartas = rotulo(VAZIO, 12, Font.PLAIN, SECUNDARIO);
    private final JLabel cartasAdversarias = rotulo(VAZIO, 12, Font.PLAIN, SECUNDARIO);
    private final Botao sessaoBotao = new Botao("Minha sessão", false);
    private final TelaSorteio sorteio = new TelaSorteio(this::atualizarControles);
    private final AvisoHabilidade avisoHabilidade = new AvisoHabilidade(sorteio::movimentoReduzido);
    private final Botao confirmar = sorteio.confirmar;
    private final Botao[] cartasFechadas = sorteio.versos;
    private final Botao voltarAoSorteio = new Botao("Voltar ao sorteio", true);
    private final Botao cancelar = new Botao("Cancelar uso da carta", false);
    private final Botao revanche = new Botao("Pedir revanche", true);
    private final Botao tentarConexao = new Botao("Tentar novamente", false);
    private final JPanel telas = new JPanel(new CardLayout());
    private final EntradaJogo entrada;
    private final JPanel resumoResultado = coluna();
    private final JLabel resultadoTitulo = rotulo("", 26, Font.BOLD, TEXTO);
    private final JLabel motivoResultado = rotulo("", 13, Font.PLAIN, SECUNDARIO);
    private final JPanel listaCartas = new JPanel(new GridLayout(0, 1, 0, 7));
    private final EnumMap<Carta, Botao> botoesCartas = new EnumMap<>(Carta.class);
    private final transient List<Integer> escolhidas = new ArrayList<>(2);
    private final JPanel lateral;
    private boolean guiaAberto;
    private final IntroducaoCartas introducao = new IntroducaoCartas();
    private final JPanel centro = new JPanel(new CardLayout());
    private final JPanel atividade = painel(13);
    private final JTextArea historico = new JTextArea(3, 20);
    private final Timer polling = new Timer(250, e -> consultar());
    private String host;

    private transient IJogo jogo;
    private Sessao sessao;
    private EstadoJogo estado;
    private transient List<Carta> cartasVisiveis = List.of();
    private boolean ocupado;
    private boolean consultando;
    private boolean aguardandoEstado;
    private boolean encerrado;
    private boolean conectado;
    private int versaoAcao;
    private String mensagemAcao = "";
    private Carta cartaAtiva;
    private int origemCarta = -1;
    private int casaEmPrevia = -1;

    private ClienteJogoGUI(String host, String reconexao) {
        super("Jogo da Velha");
        this.host = host;
        entrada = new EntradaJogo(host, reconexao, this::conectar);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel conteudo = new PainelRedimensionavel();
        conteudo.setBackground(FUNDO);
        conteudo.setBorder(new EmptyBorder(18, 22, 18, 22));
        janela = new JScrollPane(conteudo, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        janela.setBorder(null);
        janela.getViewport().setBackground(FUNDO);
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.add(faixaPartida, BorderLayout.NORTH);
        raiz.add(janela, BorderLayout.CENTER);
        telas.add(entrada, "entrada");
        telas.add(raiz, "partida");
        setContentPane(telas);
        conteudo.add(montarCabecalho(), BorderLayout.NORTH);

        JPanel area = new JPanel(new BorderLayout(12, 12));
        area.setOpaque(false);
        JPanel tabuleiro = montarTabuleiro();
        lateral = montarLateral();
        area.add(tabuleiro, BorderLayout.CENTER);
        area.add(lateral, BorderLayout.EAST);
        conteudo.add(area, BorderLayout.CENTER);

        janela.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            private boolean compacto;

            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                boolean novo = janela.getWidth() < 780;
                if (novo == compacto) return;
                compacto = novo;
                area.remove(lateral);
                area.add(lateral, compacto ? BorderLayout.SOUTH : BorderLayout.EAST);
                jogador.setVisible(!compacto);
                introducao.compactar(compacto);
                conteudo.revalidate();
                conteudo.repaint();
            }
        });

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                encerrado = true;
                polling.stop();
                sorteio.interromper();
                avisoHabilidade.encerrar();
            }
        });
        getRootPane().registerKeyboardAction(e -> cancelar.doClick(0),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        atualizarControles();
        setMinimumSize(new Dimension(440, 400));
        Rectangle tela = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(960, tela.width), Math.min(690, tela.height));
        setLocationByPlatform(true);
    }

    private static final class PainelRedimensionavel extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        PainelRedimensionavel() {
            super(new BorderLayout(0, 14));
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport viewport && getPreferredSize().height <= viewport.getHeight();
        }
        @Override public int getScrollableUnitIncrement(Rectangle area, int eixo, int direcao) { return 20; }
        @Override public int getScrollableBlockIncrement(Rectangle area, int eixo, int direcao) {
            return Math.max(20, area.height - 20);
        }
    }

    private JPanel montarCabecalho() {
        JPanel cabecalho = new JPanel(new BorderLayout(12, 0));
        cabecalho.setOpaque(false);
        cabecalho.add(rotulo("Jogo da Velha", 28, Font.BOLD, TEXTO), BorderLayout.WEST);
        JPanel perfil = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        perfil.setOpaque(false);
        perfil.add(jogador);
        perfil.add(sessaoBotao);
        cabecalho.add(perfil, BorderLayout.EAST);
        sessaoBotao.addActionListener(e -> mostrarSessao());
        return cabecalho;
    }

    private JPanel montarTabuleiro() {
        JPanel painel = painel(15);
        JPanel topo = coluna();
        JPanel perfis = new JPanel(new GridLayout(1, 2, 8, 0));
        perfis.setOpaque(false);
        for (int i = 0; i < nomes.length; i++) {
            JPanel perfil = coluna();
            nomes[i].putClientProperty("html.disable", Boolean.TRUE);
            perfil.add(nomes[i]);
            perfil.add(detalhes[i]);
            perfis.add(perfil);
        }
        topo.add(perfis);
        topo.add(Box.createVerticalStrut(12));
        topo.add(rodada);
        topo.add(Box.createVerticalStrut(4));
        topo.add(status);
        topo.add(Box.createVerticalStrut(4));
        topo.add(instrucao);
        resumoResultado.add(resultadoTitulo);
        resumoResultado.add(motivoResultado);
        resumoResultado.add(Box.createVerticalStrut(7));
        resumoResultado.add(revanche);
        topo.add(resumoResultado);
        topo.add(tentarConexao);
        tentarConexao.addActionListener(e -> consultar());
        topo.add(Box.createVerticalStrut(12));
        painel.add(topo, BorderLayout.NORTH);

        JPanel grade = new JPanel(new GridLayout(3, 3, 9, 9));
        grade.setOpaque(false);
        for (int i = 0; i < casas.length; i++) {
            int posicao = i;
            CasaJogo casa = new CasaJogo(posicao);
            casa.addActionListener(e -> agirNaCasa(posicao));
            casa.aoIndicarCasa(indicada -> {
                if (indicada) casaEmPrevia = posicao;
                else if (casaEmPrevia == posicao) casaEmPrevia = -1;
                atualizarPrevia();
            });
            casas[i] = casa;
            grade.add(casa);
        }
        centro.setOpaque(false);
        centro.add(new JLayer<>(grade, avisoHabilidade), "tabuleiro");
        JPanel guia = new JPanel(new BorderLayout(0, 10));
        guia.setOpaque(false);
        guia.add(introducao, BorderLayout.CENTER);
        guia.add(voltarAoSorteio, BorderLayout.SOUTH);
        centro.add(guia, "introducao");
        centro.add(sorteio, "sorteio");
        sorteio.guia.addActionListener(e -> {
            guiaAberto = true;
            introducao.preparar();
            mostrarTela();
        });
        topo.add(sorteio.guia);
        voltarAoSorteio.addActionListener(e -> {
            guiaAberto = false;
            introducao.encerrar();
            mostrarTela();
        });
        for (int i = 0; i < cartasFechadas.length; i++) {
            int posicao = i + 1;
            cartasFechadas[i].addActionListener(e -> {
                if (!escolhidas.remove(Integer.valueOf(posicao)) && escolhidas.size() < 2) escolhidas.add(posicao);
                atualizarControles();
            });
        }
        confirmar.addActionListener(e -> escolher());
        sorteio.leitura.addActionListener(e -> acao(() -> jogo.confirmarLeitura(sessao.token()), false));
        painel.add(centro, BorderLayout.CENTER);

        revanche.addActionListener(e -> acao(() -> jogo.solicitarReinicio(sessao.token()), true));
        JPanel base = coluna();
        base.add(Box.createVerticalStrut(9));
        base.add(rotulo("Até 3 peças por jogador. Ao colocar a 4ª, a mais antiga sai.", 12, Font.PLAIN, SECUNDARIO));
        painel.add(base, BorderLayout.SOUTH);
        return painel;
    }

    private JPanel montarLateral() {
        JPanel lateral = new JPanel() {
            private static final long serialVersionUID = 1L;
            @Override public Dimension getPreferredSize() {
                Dimension tamanho = super.getPreferredSize();
                tamanho.width = 300;
                return tamanho;
            }
        };
        lateral.setOpaque(false);
        lateral.setLayout(new BoxLayout(lateral, BoxLayout.Y_AXIS));

        JPanel painelCartas = painel(13);
        JPanel cabecalhoCartas = coluna();
        cabecalhoCartas.add(tituloCartas);
        cabecalhoCartas.add(Box.createVerticalStrut(4));
        cabecalhoCartas.add(dicaCartas);
        cabecalhoCartas.add(progressoCartas);
        cabecalhoCartas.add(Box.createVerticalStrut(7));
        painelCartas.add(cabecalhoCartas, BorderLayout.NORTH);
        listaCartas.setOpaque(false);
        JPanel lista = new JPanel(new BorderLayout());
        lista.setOpaque(false);
        lista.add(listaCartas, BorderLayout.NORTH);
        painelCartas.add(lista);

        JPanel controlesCartas = coluna();
        controlesCartas.add(Box.createVerticalStrut(7));
        controlesCartas.add(cancelar);
        controlesCartas.add(Box.createVerticalStrut(4));
        controlesCartas.add(cartasAdversarias);
        cancelar.addActionListener(e -> {
            limparAlvos();
            atualizarControles();
        });
        painelCartas.add(controlesCartas, BorderLayout.SOUTH);
        lateral.add(painelCartas);
        lateral.add(Box.createVerticalStrut(9));

        atividade.add(rotulo("Histórico de cartas", 13, Font.BOLD, TEXTO), BorderLayout.NORTH);
        historico.setEditable(false);
        historico.setBackground(PAINEL);
        historico.setForeground(SECUNDARIO);
        historico.setFont(fonte(12, Font.PLAIN));
        historico.setLineWrap(true);
        historico.setWrapStyleWord(true);
        historico.setBorder(new EmptyBorder(5, 0, 0, 6));
        JScrollPane rolagem = new JScrollPane(historico);
        rolagem.setBorder(null);
        atividade.add(rolagem);
        atividade.setMaximumSize(new Dimension(Integer.MAX_VALUE, 117));
        lateral.add(atividade);
        return lateral;
    }

    private void mostrarSessao() {
        JTextField token = new JTextField(sessao.token(), 33);
        token.setEditable(false);
        token.selectAll();
        JPanel detalhes = new JPanel(new GridLayout(0, 1, 0, 7));
        detalhes.add(new JLabel("Servidor: " + host + ":1099"));
        detalhes.add(new JLabel("Guarde seu token privado para voltar à partida."));
        detalhes.add(token);
        Object[] opcoes = {"Copiar token", "Fechar"};
        if (JOptionPane.showOptionDialog(this, detalhes, "Minha sessão", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, opcoes, opcoes[0]) == 0) token.copy();
    }

    private void conectar(EntradaJogo.Dados entradaPartida) {
        remoto(() -> {
            jogo = (IJogo) LocateRegistry.getRegistry(entradaPartida.servidor(), 1099).lookup("JogoService");
            return jogo.conectar(entradaPartida.nome(), entradaPartida.token());
        }, dados -> {
            host = entradaPartida.servidor();
            sessao = dados;
            entrada.concluir();
            ((CardLayout) telas.getLayout()).show(telas, "partida");
            jogador.setText("Você joga de  " + Apresentacao.jogador(sessao.jogadorId()));
            jogador.setForeground(sessao.jogadorId() == 1 ? X : O);
            polling.start();
            consultar();
        }, false);
    }

    private void consultar() {
        if (sessao != null) remoto(() -> jogo.obterEstado(sessao.token()), this::mostrar, true);
    }

    private void mostrar(EstadoJogo novo) {
        boolean novaRodada = estado == null || novo.rodada() != estado.rodada();
        if (novaRodada || novo.turno() != estado.turno() || !Arrays.equals(novo.turnos(), estado.turnos())) {
            limparAlvos();
        }
        if (novaRodada) {
            escolhidas.clear();
            guiaAberto = false;
            if (novo.fase() == Fase.ESCOLHA && !novo.escolheuCartas()) sorteio.preparar();
        }
        if (novo.fase() == Fase.ESCOLHA && novo.escolheuCartas() && (novaRodada || !estado.escolheuCartas())) {
            sorteio.revelar(novo.mao());
        }
        estado = novo;
        mostrarTela();
        conectado = true;
        aguardandoEstado = false;

        avisoHabilidade.receber(novo);
        List<Carta> visiveis = novo.mao();
        if (!cartasVisiveis.equals(visiveis)) montarCartas(visiveis);
        String texto = novo.historico().isEmpty() ? "As cartas usadas aparecem aqui."
                : String.join("\n", novo.historico().stream()
                        .map(uso -> Apresentacao.jogador(uso.jogadorId()) + " usou " + nomeCarta(uso.carta()))
                        .toList());
        if (!historico.getText().equals(texto)) {
            historico.setText(texto);
            historico.setCaretPosition(texto.length());
        }

        mostrarPerfis(novo);
        progressoCartas.mostrar(novo);
    }

    private void mostrarPerfis(EstadoJogo novo) {
        for (int i = 0; i < nomes.length; i++) {
            int id = i + 1;
            String marca = Apresentacao.jogador(id);
            if (i >= novo.jogadores().size()) {
                nomes[i].setText(marca + " · Vaga livre");
                detalhes[i].setText("Aguardando jogador");
                continue;
            }
            var perfil = novo.jogadores().get(i);
            String nome = perfil.nome().lines().findFirst().orElse("");
            int tamanho = nome.codePointCount(0, nome.length());
            if (tamanho > 16) nome = nome.substring(0, nome.offsetByCodePoints(0, 16)) + "…";
            String identificacao = id == novo.jogadorId() ? " · Você" : "";
            nomes[i].setText(marca + " · " + nome + identificacao);
            nomes[i].setToolTipText(marca + " · " + perfil.nome() + identificacao);
            String dados = switch (novo.fase()) {
                case ESPERA -> "Na sala";
                case ESCOLHA -> perfil.leuCartas() ? "Pronto para jogar"
                        : perfil.pronto() ? "Lendo habilidades" : "Escolhendo cartas";
                case JOGANDO -> perfil.pecas() + "/3 peças · reserva "
                        + Apresentacao.segundos(novo.reservasMs()[id]) + " s";
                case ENCERRADA -> novo.vencedor() == 0 ? "Empate"
                        : novo.vencedor() == id ? "Vitória" : "Derrota";
            };
            detalhes[i].setText(dados);
        }
    }

    private void mostrarTela() {
        boolean preparando = estado != null && estado.fase() == Fase.ESCOLHA;
        sorteio.guia.setVisible(preparando && !guiaAberto);
        lateral.setVisible(!preparando);
        ((CardLayout) centro.getLayout()).show(centro,
                preparando ? (guiaAberto ? "introducao" : "sorteio") : "tabuleiro");
        if (!preparando) {
            sorteio.interromper();
            introducao.encerrar();
        }
    }

    private void montarCartas(List<Carta> visiveis) {
        cartasVisiveis = visiveis;
        botoesCartas.clear();
        listaCartas.removeAll();
        for (Carta carta : visiveis) {
            JPanel bloco = coluna();
            Botao botao = new Botao(nomeCarta(carta), false);
            botao.setHorizontalAlignment(SwingConstants.LEFT);
            botao.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            String efeito = efeitoCarta(carta);
            botao.setToolTipText(quandoUsar(carta));
            botao.getAccessibleContext().setAccessibleDescription(efeito);
            botao.addActionListener(e -> selecionarCarta(carta));
            bloco.add(botao);
            bloco.add(Box.createVerticalStrut(2));
            bloco.add(rotulo(efeito, 11, Font.PLAIN, SECUNDARIO));
            listaCartas.add(bloco);
            botoesCartas.put(carta, botao);
        }
        listaCartas.revalidate();
        listaCartas.repaint();
    }

    private void selecionarCarta(Carta carta) {
        if (podeUsarCartas()) {
            if (carta == Carta.JOGADA_DUPLA) {
                usarCarta(carta, -1, -1);
                return;
            }
            casaEmPrevia = -1;
            cartaAtiva = cartaAtiva == carta ? null : carta;
            origemCarta = -1;
        }
        atualizarControles();
    }

    private void limparAlvos() {
        casaEmPrevia = -1;
        cartaAtiva = null;
        origemCarta = -1;
    }

    private void escolher() {
        List<Integer> cartas = List.copyOf(escolhidas);
        if (cartas.size() == 2) acao(() -> jogo.escolherCartas(sessao.token(), cartas.get(0), cartas.get(1)), false);
    }

    private void agirNaCasa(int casa) {
        if (!podeAgirNaCasa(casa)) return;
        casas[casa].reagirAoClique();
        Carta carta = cartaAtiva;
        if (carta == null || estado.duplaAtiva()) {
            acao(() -> jogo.realizarJogada(sessao.token(), casa), false);
        } else if (usaDoisAlvos(carta) && origemCarta < 0) {
            origemCarta = casa;
            atualizarControles();
        } else {
            int origem = usaDoisAlvos(carta) ? origemCarta : casa;
            int destino = usaDoisAlvos(carta) ? casa : -1;
            usarCarta(carta, origem, destino);
        }
    }

    private static boolean usaDoisAlvos(Carta carta) {
        return carta == Carta.TROCA || carta == Carta.RECUO;
    }

    private void usarCarta(Carta carta, int origem, int destino) {
        limparAlvos();
        acao(() -> jogo.usarCarta(sessao.token(), carta, origem, destino), false);
    }

    private void acao(Callable<Boolean> tarefa, boolean pedidoRevanche) {
        remoto(tarefa, aceito -> {
            mensagemAcao = aceito || pedidoRevanche ? "" : "Ação recusada. Confira o estado da partida.";
            consultar();
        }, false);
    }

    private <T> void remoto(Callable<T> tarefa, Consumer<T> conclusao, boolean consulta) {
        if (ocupado || encerrado || (consulta && consultando)) return;
        if (consulta) {
            consultando = true;
        } else {
            ocupado = true;
            aguardandoEstado = true;
            versaoAcao++;
            mensagemAcao = "";
            atualizarControles();
        }
        int versao = versaoAcao;
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception {
                return tarefa.call();
            }

            @Override protected void done() {
                if (consulta) consultando = false;
                else ocupado = false;
                if (encerrado) return;
                if (consulta && versao != versaoAcao) {
                    consultar();
                    return;
                }
                try {
                    conclusao.accept(get());
                } catch (InterruptedException erro) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException erro) {
                    conectado = false;
                    aguardandoEstado = false;
                    if (sessao == null) entrada.falhou(descreverFalhaEntrada(erro.getCause()));
                } finally {
                    atualizarControles();
                }
            }
        }.execute();
    }

    private static String descreverFalhaEntrada(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof SecurityException) return "Token inválido para este servidor.";
            if (causa instanceof IllegalStateException) return "A partida já tem dois jogadores.";
        }
        return "Servidor indisponível. Confira o endereço.";
    }

    private void atualizarControles() {
        boolean escolhendo = escolhendo();
        boolean terminou = estado != null && estado.fase() == Fase.ENCERRADA;
        boolean podeEscolher = escolhendo && podeInteragir() && !sorteio.embaralhando();
        boolean cartasAtivas = podeUsarCartas();
        for (int i = 0; i < cartasFechadas.length; i++) {
            boolean marcada = escolhidas.contains(i + 1);
            cartasFechadas[i].setSelected(marcada);
            cartasFechadas[i].setText("◆  Carta " + (i + 1) + (marcada ? " ✓" : ""));
            cartasFechadas[i].setVisible(escolhendo && i < estado.quantidadeCartasFechadas());
            cartasFechadas[i].setEnabled(podeEscolher && (marcada || escolhidas.size() < 2));
        }
        for (var item : botoesCartas.entrySet()) {
            Botao botao = item.getValue();
            boolean marcada = item.getKey() == cartaAtiva;
            botao.setSelected(marcada);
            int ordem = escolhendo ? -1 : estado.mao().indexOf(item.getKey());
            if (!escolhendo && ordem >= 0 && estado.mao().size() == 1) ordem = 1;
            String prefixo = ordem < 0 ? "" : (ordem + 1) + "ª habilidade · ";
            botao.setText(prefixo + nomeCarta(item.getKey()) + (marcada ? "  ✓" : ""));
            botao.setEnabled(cartasAtivas && item.getKey() == estado.mao().getFirst());
        }
        atividade.setVisible(estado != null && (estado.fase() == Fase.JOGANDO || terminou));
        confirmar.setVisible(escolhendo);
        confirmar.setText(ocupado ? "Confirmando…" : "Confirmar · " + escolhidas.size() + "/2");
        boolean emRevelacao = estado != null && estado.fase() == Fase.ESCOLHA && estado.escolheuCartas();
        sorteio.leitura.setVisible(emRevelacao);
        sorteio.leitura.setText(emRevelacao && estado.leuCartas() ? "Aguardando adversário"
                : ocupado && emRevelacao ? "Confirmando…" : "Já li minhas habilidades");
        sorteio.leitura.setEnabled(emRevelacao && !estado.leuCartas() && !sorteio.revelando() && podeInteragir());
        sorteio.orientar(escolhendo ? (sorteio.embaralhando() ? "Embaralhando as cartas…" : "Escolha duas cartas pelo verso.")
                : emRevelacao && estado.leuCartas() ? "A partida começa quando os dois estiverem prontos."
                : "Leia suas duas habilidades na ordem sorteada.");
        confirmar.setEnabled(podeEscolher && escolhidas.size() == 2);
        cancelar.setVisible(cartaAtiva != null);
        cancelar.setEnabled(cartaAtiva != null && cartasAtivas);
        sessaoBotao.setEnabled(sessao != null);
        tentarConexao.setVisible(sessao != null && !conectado);
        tentarConexao.setEnabled(!consultando && !ocupado);
        resumoResultado.setVisible(terminou);
        if (terminou) {
            boolean ganhou = estado.vencedor() == estado.jogadorId();
            resultadoTitulo.setText(estado.vencedor() == 0 ? "Empate" : ganhou ? "Vitória" : "Derrota");
            resultadoTitulo.setForeground(estado.vencedor() == 0 ? TEXTO : ganhou ? X : O);
            motivoResultado.setText(motivoDaPartida());
        }
        revanche.setVisible(terminou);
        revanche.setEnabled(terminou && podeInteragir() && !estado.pediuRevanche());
        revanche.setText(terminou && estado.pediuRevanche() ? "Aguardando adversário"
                : terminou && estado.pedidosRevanche() > 0 ? "Aceitar revanche" : "Pedir revanche");
        status.setText(tituloEstado());
        status.setForeground(conectado && estado != null && (estado.fase() == Fase.JOGANDO && estado.turno() == estado.jogadorId()
                || terminou && estado.vencedor() == estado.jogadorId()) ? X : TEXTO);
        String proximaAcao = instrucaoAtual();
        instrucao.setText(proximaAcao);
        boolean jogando = estado != null && estado.fase() == Fase.JOGANDO;
        status.setVisible(!jogando && (!terminou || !conectado));
        instrucao.setVisible(!jogando && (!terminou || !conectado));
        faixaPartida.mostrar(estado, conectado, proximaAcao);
        rodada.setText(estado == null || estado.rodada() == 0 ? "Sala multiplayer" : "Partida " + estado.rodada());
        boolean liberadas = estado != null && estado.cartasLiberadas();
        tituloCartas.setText(escolhendo ? "Escolha suas cartas" : liberadas ? "Carta disponível" : "Suas cartas");
        tituloCartas.setForeground(liberadas ? X : TEXTO);
        dicaCartas.setText(dicaCartas());
        cartasAdversarias.setVisible(!escolhendo && estado != null && estado.totalJogadores() == 2);
        cartasAdversarias.setText(estado == null || estado.totalJogadores() < 2 ? VAZIO
                : "Cartas do adversário: " + estado.cartasAdversarias());
        for (int i = 0; i < casas.length; i++) {
            CasaJogo casa = casas[i];
            casa.setEnabled(podeAgirNaCasa(i));
            if (estado != null) {
                int posicao = i;
                boolean venceu = Arrays.stream(estado.linhaVencedora()).anyMatch(p -> p == posicao);
                casa.mostrar(estado.tabuleiro()[i], estado.idades()[i], estado.escudos()[i],
                        estado.bloqueios()[i] != 0, venceu, origemCarta == i);
            }
        }
        atualizarPrevia();
    }

    private void atualizarPrevia() {
        boolean colocando = casaEmPrevia >= 0 && podeAgirNaCasa(casaEmPrevia)
                && (cartaAtiva == null || estado.duplaAtiva());
        int sai = colocando ? pecaQueSai(estado) : -1;
        char marca = colocando ? Apresentacao.jogador(estado.jogadorId()).charAt(0) : '-';
        for (int i = 0; i < casas.length; i++) {
            boolean destino = origemCarta >= 0 && podeAgirNaCasa(i);
            casas[i].mostrarPrevia(i == casaEmPrevia ? marca : '-', i == sai, destino);
        }
    }

    private static int pecaQueSai(EstadoJogo estado) {
        char minhaMarca = Apresentacao.jogador(estado.jogadorId()).charAt(0);
        int quantidade = 0;
        int antiga = -1;
        for (int i = 0; i < estado.tabuleiro().length; i++) {
            if (estado.tabuleiro()[i] == minhaMarca) {
                quantidade++;
                if (estado.idades()[i] == 1) antiga = i;
            }
        }
        return quantidade == 3 ? antiga : -1;
    }

    private String tituloEstado() {
        if (estado == null) return "Conectando…";
        if (!conectado) return "Conexão perdida";
        return switch (estado.fase()) {
            case ESPERA -> "Aguardando adversário";
            case ESCOLHA -> escolhendo() ? "Prepare sua mão"
                    : estado.leuCartas() ? "Aguardando adversário" : "Sua mão foi revelada";
            case JOGANDO -> estado.turno() == estado.jogadorId() ? "Sua vez" : "Vez do adversário";
            case ENCERRADA -> Apresentacao.status(estado);
        };
    }

    private String motivoDaPartida() {
        return switch (estado.resultado()) {
            case LINHA -> Apresentacao.jogador(estado.vencedor()) + " completou uma linha de três.";
            case ABANDONO -> Apresentacao.jogador(3 - estado.vencedor()) + " abandonou a partida.";
            case EMPATE_LINHAS -> "Os dois jogadores completaram uma linha.";
            case LIMITE_TURNOS -> "A partida atingiu o limite de turnos.";
            case ABANDONO_MUTUO -> "Os dois jogadores ficaram desconectados.";
            case SEM_RESULTADO -> "";
        };
    }

    private String instrucaoAtual() {
        if (!mensagemAcao.isEmpty()) return mensagemAcao;
        if (estado == null) return "Conectando a " + host + ":1099";
        if (!conectado) return "Tentando restabelecer a conexão.";
        return switch (estado.fase()) {
            case ESPERA -> "Abra um segundo cliente no mesmo servidor.";
            case ESCOLHA -> escolhendo() ? "Os nomes ficam ocultos até confirmar."
                    : "Confira a ordem e confirme quando estiver pronto.";
            case JOGANDO -> instrucaoJogada();
            case ENCERRADA -> estado.pediuRevanche() ? "Aguardando a confirmação do adversário."
                    : estado.pedidosRevanche() > 0 ? "Seu adversário pediu revanche." : "Jogue novamente com uma revanche.";
        };
    }

    private String instrucaoJogada() {
        if (estado.duplaAtiva()) {
            int restantes = estado.colocacoesRestantes();
            String contagem = restantes == 1 ? "1 colocação restante" : restantes + " colocações restantes";
            return estado.turno() == estado.jogadorId() ? "Jogada dupla · " + contagem + ". Escolha uma casa."
                    : "Jogada dupla de " + Apresentacao.jogador(estado.turno()) + " · " + contagem + ".";
        }
        if (estado.turno() != estado.jogadorId()) return "Aguarde a jogada do adversário.";
        if (cartaAtiva == null) return "Clique em uma casa livre para jogar.";
        return switch (cartaAtiva) {
            case REMOVER -> "Remover: clique em uma peça adversária sem escudo.";
            case BLOQUEIO -> "Bloqueio: clique na casa vazia que quer bloquear.";
            case ESCUDO -> "Escudo: clique na sua peça que quer proteger.";
            case RENOVAR -> "Renovar: clique na peça que quer tornar mais nova.";
            case RECUO -> origemCarta < 0 ? "Recuo: escolha a peça que quer mover."
                    : "Recuo: escolha uma casa livre.";
            case TROCA -> origemCarta < 0 ? "Troca: clique primeiro em uma peça sua."
                    : "Troca: clique agora em uma peça adversária.";
            case JOGADA_DUPLA -> "Clique em uma casa livre.";
        };
    }

    private String dicaCartas() {
        if (escolhendo()) return "Escolha duas cartas fechadas.";
        if (estado == null || estado.fase() == Fase.ESPERA) return "Você escolhe suas cartas antes de jogar.";
        if (estado.fase() == Fase.ESCOLHA) return "Ordem sorteada · sua mão é secreta.";
        if (estado.fase() == Fase.ENCERRADA) return "Partida encerrada.";
        if (estado.duplaAtiva()) return "Jogada dupla em andamento.";
        if (estado.mao().isEmpty()) return "Você usou todas as suas cartas.";
        if (!estado.cartasLiberadas()) {
            return estado.turnos()[estado.jogadorId()] == 0 ? "Ordem sorteada. Jogue para carregar."
                    : "Conclua um turno seu para carregar a carta.";
        }
        if (estado.turno() != estado.jogadorId()) return "Disponíveis na sua vez.";
        if (cartaAtiva != null) return "Escolha um alvo destacado no tabuleiro.";
        return "Use uma carta ou coloque uma peça.";
    }

    private boolean escolhendo() {
        return estado != null && estado.fase() == Fase.ESCOLHA && !estado.escolheuCartas();
    }

    private boolean podeInteragir() {
        return conectado && !ocupado && !aguardandoEstado;
    }

    private boolean minhaVez() {
        return podeInteragir() && estado != null && estado.fase() == Fase.JOGANDO
                && estado.turno() == estado.jogadorId();
    }

    private boolean podeUsarCartas() {
        return minhaVez() && estado.cartasLiberadas() && !estado.duplaAtiva();
    }

    private boolean podeAgirNaCasa(int casa) {
        if (!minhaVez()) return false;
        char marca = estado.tabuleiro()[casa];
        char minhaMarca = estado.jogadorId() == 1 ? 'X' : 'O';
        if (cartaAtiva == null || estado.duplaAtiva()) return marca == '-' && estado.bloqueios()[casa] != estado.jogadorId();
        boolean minha = marca == minhaMarca;
        boolean adversaria = marca != '-' && !minha;
        boolean semEscudo = estado.escudos()[casa] == 0;
        return switch (cartaAtiva) {
            case REMOVER -> adversaria && semEscudo;
            case BLOQUEIO -> marca == '-' && estado.bloqueios()[casa] == 0;
            case ESCUDO, RENOVAR -> minha;
            case RECUO -> origemCarta < 0 ? minha : marca == '-' && estado.bloqueios()[casa] != estado.jogadorId();
            case TROCA -> semEscudo && (origemCarta < 0 ? minha : adversaria);
            case JOGADA_DUPLA -> false;
        };
    }

    static String nomeCarta(Carta carta) {
        return switch (carta) {
            case REMOVER -> "Remover";
            case BLOQUEIO -> "Bloqueio";
            case ESCUDO -> "Escudo";
            case RECUO -> "Recuo";
            case RENOVAR -> "Renovar";
            case TROCA -> "Troca";
            case JOGADA_DUPLA -> "Jogada dupla";
        };
    }

    static String quandoUsar(Carta carta) {
        return switch (carta) {
            case REMOVER -> "Use para desfazer uma ameaça do adversário. Encerra o turno.";
            case BLOQUEIO -> "Use para fechar uma casa importante antes da próxima jogada rival. Encerra o turno.";
            case RECUO -> "Reposicione uma peça sem gastar sua idade. Encerra o turno.";
            case RENOVAR -> "Preserve uma peça importante da próxima remoção por idade. Encerra o turno.";
            case ESCUDO -> "Use para proteger uma peça importante contra Remover e Troca. Encerra o turno.";
            case TROCA -> "Use para montar uma linha ou desfazer uma ameaça. Confira as duas linhas antes da troca.";
            case JOGADA_DUPLA -> "Use quando duas colocações ajudarem a montar uma linha. Ativar gasta a carta.";
        };
    }

    static String efeitoCarta(Carta carta) {
        return switch (carta) {
            case REMOVER -> "Retire uma peça adversária sem escudo.";
            case BLOQUEIO -> "Feche uma casa vazia por um turno.";
            case ESCUDO -> "Proteja uma peça sua por três turnos.";
            case RECUO -> "Mova sua peça para uma casa livre.";
            case RENOVAR -> "Torne uma peça sua a mais recente.";
            case TROCA -> "Troque uma peça sua por uma adversária.";
            case JOGADA_DUPLA -> "Coloque até duas peças neste turno.";
        };
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            String host = args.length > 0 ? args[0] : "localhost";
            String reconexao = args.length > 1 && !args[1].isBlank() ? args[1] : null;
            ClienteJogoGUI janela = new ClienteJogoGUI(host, reconexao);
            janela.setVisible(true);
            if (reconexao != null) janela.entrada.enviar();
        });
    }
}
