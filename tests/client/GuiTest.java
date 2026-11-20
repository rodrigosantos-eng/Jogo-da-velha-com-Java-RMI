package client;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.EstadoJogo.Fase;
import interfaces.IJogo;
import interfaces.Sessao;
import server.JogoServant;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.lang.reflect.Field;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.random.RandomGenerator;
import java.util.Random;
import javax.swing.*;

public final class GuiTest {
    public static void main(String[] args) throws Exception {
        ClienteJogoGUI x = novaEntrada();
        var formularioX = edt(() -> campo(x, "entrada", EntradaJogo.class));
        edt(() -> {
            formularioX.enviar.doClick(0);
            if (!campo(formularioX, "aviso", JLabel.class).getText().contains("nome")) {
                throw new AssertionError("Validação do nome obrigatório");
            }
            campo(formularioX, "nome", JTextField.class).setText("Jogador X");
            formularioX.enviar.doClick(0);
            return null;
        });
        esperar(() -> edt(() -> formularioX.enviar.getText().equals("Tentar novamente")
                && campo(formularioX, "aviso", JLabel.class).getText().contains("Servidor indisponível")),
                "Servidor indisponível oferece nova tentativa");
        var registry = LocateRegistry.createRegistry(1099);
        var deslocamento = new AtomicLong();
        var construtor = JogoServant.class.getDeclaredConstructor(int.class, LongSupplier.class, RandomGenerator.class);
        construtor.setAccessible(true);
        LongSupplier relogio = () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) + deslocamento.get();
        try (var servente = construtor.newInstance(1100, relogio, new Random(args.length == 0 ? 0 : Long.parseLong(args[0])))) {
            registry.rebind("JogoService", servente);
            var remoto = (IJogo) LocateRegistry.getRegistry("127.0.0.1", 1099).lookup("JogoService");
            clicar(formularioX.enviar, "Tenta novamente quando o servidor está disponível");
            esperarSessao(x);
            ClienteJogoGUI invalido = novaEntrada();
            edt(() -> {
                invalido.setSize(440, 400);
                return null;
            });
            enviarFormulario(invalido, "tokenReconexao", "token-invalido");
            esperar(() -> edt(() -> {
                var entrada = campo(invalido, "entrada", EntradaJogo.class);
                var aviso = campo(entrada, "aviso", JLabel.class);
                entrada.enviar.scrollRectToVisible(new java.awt.Rectangle(entrada.enviar.getSize()));
                return aviso.getText().contains("Token inválido") && aviso.getVisibleRect().height > 0
                        && campo(invalido, "sessao", Sessao.class) == null;
            }), "Token inválido é rejeitado na tela inicial");
            fechar(invalido);
            ClienteJogoGUI o = entrar("Jogador O");
            String tokenX = edt(() -> campo(x, "sessao", Sessao.class).token());
            String tokenO = edt(() -> campo(o, "sessao", Sessao.class).token());
            esperar(() -> edt(() -> campo(x, "cartasFechadas", JButton[].class)[3].isEnabled()), "Oferta antes da seleção");
            edt(() -> {
                var oferta = List.of(campo(x, "cartasFechadas", JButton[].class));
                if (!botoesCartas(x).isEmpty() || !oferta.getFirst().getText().contains("Carta 1")) {
                    throw new AssertionError("A seleção mostra somente versos numerados");
                }
                var primeira = oferta.getFirst();
                primeira.getActionMap().get("selecionarCarta").actionPerformed(
                        new java.awt.event.ActionEvent(primeira, 0, "Enter"));
                verificarSemAcao(x, "Uma carta não pode ser confirmada");
                oferta.get(1).doClick();
                var confirmar = campo(x, "confirmar", JButton.class);
                if (!confirmar.isEnabled() || !confirmar.getText().contains("2/2")) {
                    throw new AssertionError("Duas escolhas habilitam a confirmação e atualizam a contagem");
                }
                if (oferta.get(2).isEnabled() || oferta.get(3).isEnabled()) {
                    throw new AssertionError("O limite é de duas escolhas");
                }
                oferta.get(0).doClick();
                if (!oferta.get(2).isEnabled()) throw new AssertionError("Pode desmarcar e substituir uma escolha");
                oferta.get(1).doClick();
                return null;
            });
            esperar(() -> edt(() -> {
                var nomes = campo(x, "nomes", JLabel[].class);
                return nomes[0].getText().contains("Jogador X · Você")
                        && nomes[1].getText().contains("Jogador O");
            }), "Identidades dos jogadores na tela de seleção");
            clicar(edt(() -> campo(x, "sorteio", TelaSorteio.class).guia), "Abre guia separado");
            esperar(() -> edt(() -> campo(x, "introducao", JPanel.class).isShowing()),
                    "Introdução das habilidades antes da partida");
            edt(() -> {
                var intro = campo(x, "introducao", IntroducaoCartas.class);
                var titulo = IntroducaoCartas.class.getDeclaredField("titulo");
                titulo.setAccessible(true);
                var rotulo = (JLabel) titulo.get(intro);
                String anterior = rotulo.getText();
                encontrar(intro, JButton.class, "proximaHabilidade").doClick();
                if (anterior.equals(rotulo.getText())) throw new AssertionError("Navegação entre habilidades");
                return null;
            });
            clicar(campo(x, "voltarAoSorteio", JButton.class), "Volta ao sorteio");
            edt(() -> {
                x.setSize(440, 400);
                return null;
            });
            esperar(() -> edt(() -> {
                var janela = campo(x, "janela", JScrollPane.class);
                var confirmar = campo(x, "confirmar", JButton.class);
                var viewport = janela.getViewport();
                var botao = SwingUtilities.convertRectangle(confirmar.getParent(), confirmar.getBounds(), viewport.getView());
                if (!janela.getVerticalScrollBar().isVisible()) return false;
                confirmar.scrollRectToVisible(new java.awt.Rectangle(confirmar.getSize()));
                return viewport.getViewRect().contains(botao);
            }), "Janela compacta permite alcançar a confirmação");
            edt(() -> {
                x.setSize(960, 690);
                return null;
            });
            edt(() -> {
                var tela = campo(o, "sorteio", TelaSorteio.class);
                campo(tela, "movimentoReduzido", JCheckBox.class).doClick();
                return null;
            });
            escolher(x);
            escolher(o);
            esperar(() -> edt(() -> {
                var tela = campo(o, "sorteio", TelaSorteio.class);
                return tela.leitura.isEnabled() && !tela.revelando();
            }), "Movimento reduzido mantém a confirmação disponível");
            ler(x);
            if (remoto.obterEstado(tokenO).fase() != Fase.ESCOLHA) {
                throw new AssertionError("Uma leitura não inicia a partida");
            }
            ler(o);

            ClienteJogoGUI primeiro = remoto.obterEstado(tokenX).turno() == 1 ? x : o;
            ClienteJogoGUI segundo = primeiro == x ? o : x;
            esperar(() -> edt(() -> campo(primeiro, "casas", JButton[].class)[0].isEnabled()),
                    "Primeiro jogador liberado após as duas escolhas");
            edt(() -> {
                if (campo(segundo, "casas", JButton[].class)[0].isEnabled()
                        || botoesCartas(primeiro).values().stream().anyMatch(JButton::isEnabled)) {
                    throw new AssertionError("Jogadas fora de turno e cartas na abertura devem ficar bloqueadas");
                }
                return null;
            });
            esperar(() -> edt(() -> campo(primeiro, "progressoCartas", JPanel.class).isShowing()
                    && campo(primeiro, "dicaCartas", JLabel.class).getText().contains("carregar")),
                    "Progresso de desbloqueio na abertura");
            esperar(() -> edt(() -> textoTurno(primeiro).startsWith("Sua vez · ")
                    && textoTurno(segundo).startsWith("Vez de ")), "Faixa identifica o turno nas duas janelas");
            edt(() -> {
                primeiro.setSize(440, 400);
                return null;
            });
            esperar(() -> edt(() -> {
                var janela = campo(primeiro, "janela", JScrollPane.class);
                var cartas = campo(primeiro, "tituloCartas", JLabel.class);
                cartas.scrollRectToVisible(new java.awt.Rectangle(cartas.getSize()));
                var faixa = campo(primeiro, "faixaPartida", FaixaPartida.class);
                return janela.getViewport().getViewPosition().y > 0 && faixa.isShowing()
                        && !SwingUtilities.isDescendingFrom(faixa, janela);
            }), "Relógio permanece fixo ao rolar até as cartas em 440 × 400");
            var tamanho = edt(() -> campo(primeiro, "faixaPartida", FaixaPartida.class).getSize());
            deslocamento.addAndGet(remoto.obterEstado(tokenX).restanteMs() - 2_700);
            esperar(() -> edt(() -> {
                var faixa = campo(primeiro, "faixaPartida", FaixaPartida.class);
                var alerta = campo(faixa, "alerta", JLabel.class);
                return alerta.isVisible() && alerta.getText().equals("Tempo acabando")
                        && tamanho.equals(faixa.getSize());
            }), "Alerta visual surge sem redimensionar a faixa");
            jogar(primeiro, 0);
            edt(() -> {
                primeiro.setSize(960, 690);
                return null;
            });
            esperar(() -> edt(() -> textoTurno(segundo).startsWith("Sua vez · ")),
                    "Faixa acompanha a troca de turno");
            esperar(() -> edt(() -> {
                var painel = campo(primeiro, "progressoCartas", ProgressoCartas.class);
                var barras = ProgressoCartas.class.getDeclaredField("barras");
                barras.setAccessible(true);
                var valores = (JProgressBar[]) barras.get(painel);
                return valores[0].getValue() + valores[1].getValue() == 100;
            }), "O primeiro turno preenche a barra do jogador");
            for (int casa : new int[]{3, 1, 4, 2}) jogar(casa < 3 ? primeiro : segundo, casa);
            edt(() -> {
                primeiro.setSize(440, 400);
                return null;
            });
            esperar(() -> edt(() -> {
                var titulo = campo(primeiro, "resultadoTitulo", JLabel.class);
                var motivo = campo(primeiro, "motivoResultado", JLabel.class);
                var casas = campo(primeiro, "casas", JButton[].class);
                var botao = campo(primeiro, "revanche", JButton.class);
                botao.scrollRectToVisible(new java.awt.Rectangle(botao.getSize()));
                return titulo.isShowing() && titulo.getText().equals("Vitória") && titulo.getVisibleRect().height > 0
                        && motivo.getText().contains("linha de três") && botao.getVisibleRect().height > 0
                        && campo(casas[0], "vencedora", Boolean.class) && campo(casas[2], "vencedora", Boolean.class);
            }), "Motivo, linha vencedora e revanche na janela compacta");
            esperar(() -> edt(() -> campo(segundo, "resultadoTitulo", JLabel.class).getText().equals("Derrota")),
                    "Tela de derrota");
            clicar(campo(primeiro, "revanche", JButton.class), "Pedido de revanche");
            esperar(() -> edt(() -> campo(primeiro, "revanche", JButton.class).getText().equals("Aguardando adversário")
                    && campo(segundo, "revanche", JButton.class).getText().equals("Aceitar revanche")),
                    "Só um pedido deixa o resultado disponível");
            if (remoto.obterEstado(tokenX).fase() != Fase.ENCERRADA) {
                throw new AssertionError("Revanche exige os dois pedidos");
            }
            clicar(campo(segundo, "revanche", JButton.class), "Aceite de revanche");
            edt(() -> {
                primeiro.setSize(960, 690);
                return null;
            });
            esperar(() -> remoto.obterEstado(tokenX).fase() == Fase.ESCOLHA, "Nova seleção após revanche");
            if (remoto.obterEstado(tokenX).turno() == (primeiro == x ? 1 : 2)) {
                throw new AssertionError("O perdedor deve iniciar a revanche");
            }

            fechar(x);
            ClienteJogoGUI reconectado = abrir(tokenX);
            esperar(() -> edt(() -> tokenX.equals(campo(reconectado, "sessao", Sessao.class).token())),
                    "Reconexão mantém a sessão e o token");
            ClienteJogoGUI abreRevanche = segundo == x ? reconectado : o;
            ClienteJogoGUI outro = abreRevanche == o ? reconectado : o;
            String tokenInicial = abreRevanche == o ? tokenO : tokenX;
            escolher(abreRevanche);
            esperar(() -> edt(() -> campo(abreRevanche, "dicaCartas", JLabel.class).getText().contains("Ordem sorteada")),
                    "Ordem sorteada revelada antes da partida");
            Carta escolha = remoto.obterEstado(tokenInicial).mao().getFirst();
            escolher(outro);
            ler(abreRevanche);
            ler(outro);
            esperar(() -> remoto.obterEstado(tokenX).fase() == Fase.JOGANDO, "Revanche começou");
            EstadoJogo quadroSemDuasColocacoes = remoto.obterEstado(tokenInicial);
            for (int casa : new int[]{0, 1, 2, 3, 7, 8}) {
                jogar(casa == 0 || casa == 2 || casa == 7 ? abreRevanche : outro, casa);
            }
            esperar(() -> edt(() -> campo(abreRevanche, "tituloCartas", JLabel.class)
                    .getText().equals("Carta disponível")), "Destaque da carta disponível");
            esperar(() -> edt(() -> campo(abreRevanche, "casas", JButton[].class)[4].isEnabled()),
                    "Tabuleiro atualizado antes de indicar o alvo");
            edt(() -> {
                indicar(abreRevanche, 4, true, false);
                exigirDescricao(abreRevanche, 4, "prévia de ", true);
                exigirDescricao(abreRevanche, 0, "sai nesta jogada", true);
                indicar(abreRevanche, 4, false, false);
                exigirDescricao(abreRevanche, 4, "prévia de ", false);
                indicar(abreRevanche, 0, true, false);
                exigirDescricao(abreRevanche, 0, "prévia de ", false);
                indicar(abreRevanche, 4, true, true);
                exigirDescricao(abreRevanche, 4, "prévia de ", true);
                indicar(abreRevanche, 4, false, true);
                exigirDescricao(abreRevanche, 0, "sai nesta jogada", false);
                indicar(outro, 4, true, false);
                exigirDescricao(outro, 4, "prévia de ", false);
                return null;
            });
            String tokenOutro = abreRevanche == o ? tokenX : tokenO;
            if (remoto.obterEstado(tokenOutro).mao().size() != 2) throw new AssertionError("Mão do adversário");
            edt(() -> {
                outro.setSize(440, 480);
                return null;
            });
            EstadoJogo antesDaCarta = remoto.obterEstado(tokenInicial);
            int alvo = switch (escolha) {
                case REMOVER -> 1;
                case BLOQUEIO, JOGADA_DUPLA -> 4;
                default -> 0;
            };
            clicar(edt(() -> botoesCartas(abreRevanche).get(escolha)), "Carta liberada no painel");
            if (escolha != Carta.JOGADA_DUPLA) {
                esperar(() -> edt(() -> {
                    var faixa = campo(abreRevanche, "faixaPartida", FaixaPartida.class);
                    return campo(faixa, "acao", JLabel.class).getText().startsWith(ClienteJogoGUI.nomeCarta(escolha));
                }), "A faixa indica o alvo da habilidade");
                boolean doisAlvos = escolha == Carta.TROCA || escolha == Carta.RECUO;
                int destino = escolha == Carta.TROCA ? 3 : 4;
                if (doisAlvos) {
                    jogar(abreRevanche, 0);
                    edt(() -> {
                        var casas = campo(abreRevanche, "casas", JButton[].class);
                        if (!casas[0].isSelected()) throw new AssertionError("Origem fica marcada");
                        exigirDescricao(abreRevanche, destino, "destino válido", true);
                        exigirDescricao(abreRevanche, destino, "prévia de ", false);
                        return null;
                    });
                }
                clicar(campo(abreRevanche, "cancelar", JButton.class), "Cancelar o uso sem gastar carta");
                if (doisAlvos) edt(() -> {
                    exigirDescricao(abreRevanche, destino, "destino válido", false);
                    return null;
                });
                if (remoto.obterEstado(tokenInicial).mao().size() != 2) {
                    throw new AssertionError("O cancelamento deve preservar a carta");
                }
                clicar(edt(() -> botoesCartas(abreRevanche).get(escolha)), "Selecionar carta novamente");
            }
            if (escolha == Carta.JOGADA_DUPLA) {
                verificarAvisos(abreRevanche, outro, escolha);
                verificarQuadrosDaCarta(antesDaCarta, remoto.obterEstado(tokenInicial), quadroSemDuasColocacoes);
                esperar(() -> edt(() -> textoAcao(outro).contains("2 colocações restantes")),
                        "Adversário vê as duas colocações da Jogada dupla");
                jogarDuranteAviso(abreRevanche, alvo);
                esperar(() -> edt(() -> textoAcao(outro).contains("1 colocação restante")),
                        "Contagem da dupla acompanha a primeira colocação");
            } else {
                jogar(abreRevanche, alvo);
            }
            switch (escolha) {
                case RECUO -> jogar(abreRevanche, 4);
                case TROCA -> jogar(abreRevanche, 3);
                case JOGADA_DUPLA -> {
                    esperar(() -> edt(() -> campo(abreRevanche, "casas", JButton[].class)[6].isEnabled()),
                            "Segunda colocação da dupla disponível");
                    edt(() -> {
                        indicar(abreRevanche, 6, true, true);
                        exigirDescricao(abreRevanche, 2, "sai nesta jogada", true);
                        exigirDescricao(abreRevanche, 0, "sai nesta jogada", false);
                        return null;
                    });
                    jogar(abreRevanche, 6);
                }
                default -> { }
            }
            esperar(() -> edt(() -> campo(outro, "historico", JTextArea.class).getText()
                    .contains(ClienteJogoGUI.nomeCarta(escolha))), "Carta aplicada e revelada ao adversário");
            esperar(() -> edt(() -> campo(abreRevanche, "dicaCartas", JLabel.class)
                    .getText().contains("carregar")), "Segunda carta em recarga após o uso");
            var finalDaAcao = remoto.obterEstado(tokenOutro);
            if (escolha != Carta.JOGADA_DUPLA) {
                verificarQuadrosDaCarta(antesDaCarta, finalDaAcao, quadroSemDuasColocacoes);
            }
            boolean aplicado = switch (escolha) {
                case REMOVER -> finalDaAcao.tabuleiro()[alvo] == '-';
                case BLOQUEIO -> finalDaAcao.bloqueios()[alvo] == finalDaAcao.jogadorId();
                case RECUO -> finalDaAcao.tabuleiro()[0] == '-' && finalDaAcao.idades()[4] == 1;
                case RENOVAR -> finalDaAcao.idades()[0] == 3;
                case ESCUDO -> finalDaAcao.escudos()[0] == 3;
                case TROCA -> finalDaAcao.idades()[3] == 1 && finalDaAcao.idades()[0] == 2;
                case JOGADA_DUPLA -> finalDaAcao.idades()[4] == 2 && finalDaAcao.idades()[6] == 3;
            };
            if (finalDaAcao.cartasAdversarias() != 1 || !aplicado) {
                throw new AssertionError("Efeito da carta e contagem pública");
            }
            if (escolha == Carta.REMOVER || escolha == Carta.BLOQUEIO) {
                esperar(() -> edt(() -> campo(outro, "casas", JButton[].class)[5].isEnabled()),
                        "Cliente recebeu o turno após a carta");
                edt(() -> {
                    int casa = escolha == Carta.REMOVER ? 5 : 4;
                    indicar(outro, casa, true, false);
                    exigirDescricao(outro, casa, "prévia de ", escolha == Carta.REMOVER);
                    for (int posicao : new int[]{1, 3, 8}) exigirDescricao(outro, posicao, "sai nesta jogada", false);
                    return null;
                });
            }
            if (escolha != Carta.JOGADA_DUPLA) {
                verificarAvisos(abreRevanche, outro, escolha);
                long tempo = remoto.obterEstado(tokenOutro).restanteMs();
                esperar(() -> remoto.obterEstado(tokenOutro).restanteMs() + 30 < tempo,
                        "O relógio continua correndo durante o aviso");
                jogarDuranteAviso(outro, 5);
            } else {
                jogar(outro, 5);
            }
            edt(() -> {
                if (botoesCartas(abreRevanche).values().stream().anyMatch(JButton::isEnabled)) {
                    throw new AssertionError("O turno adversário não libera a segunda carta na interface");
                }
                return null;
            });
            jogar(abreRevanche, escolha == Carta.JOGADA_DUPLA ? 0 : 6);
            jogar(outro, 1);
            esperar(() -> edt(() -> botoesCartas(abreRevanche).values().stream().anyMatch(JButton::isEnabled)),
                    "Segunda carta disponível após um turno próprio");
            esperar(() -> edt(() -> aviso(outro).avisoAtual() == null),
                    "O mesmo evento não é reexibido pelo polling");
            fechar(outro);
            ClienteJogoGUI voltou = abrir(tokenOutro);
            esperar(() -> edt(() -> campo(voltou, "historico", JTextArea.class).getText()
                    .contains(ClienteJogoGUI.nomeCarta(escolha))), "Reconexão recupera o histórico");
            edt(() -> {
                if (aviso(voltou).avisoAtual() != null) throw new AssertionError("Reconexão não repete aviso antigo");
                return null;
            });
            UnicastRemoteObject.unexportObject(servente, true);
            esperar(() -> edt(() -> {
                var tentar = campo(voltou, "tentarConexao", JButton.class);
                return tentar.isShowing() && tentar.getText().equals("Tentar novamente")
                        && textoTurno(voltou).equals("Conexão perdida");
            }), "Sessão ativa sinaliza perda de conexão e oferece tentativa");
            System.out.println("GuiTest: seleção, dois jogadores, vitória, revanche, reconexão e carta aprovados (" + escolha + ").");
        } finally {
            edt(() -> {
                for (Window janela : Window.getWindows()) janela.dispose();
                return null;
            });
            UnicastRemoteObject.unexportObject(registry, true);
        }
    }

    private static ClienteJogoGUI entrar(String nome) throws Exception {
        return entrarPeloFormulario("nome", nome);
    }

    private static ClienteJogoGUI abrir(String token) throws Exception {
        return entrarPeloFormulario("tokenReconexao", token);
    }

    private static ClienteJogoGUI entrarPeloFormulario(String campo, String valor) throws Exception {
        ClienteJogoGUI gui = novaEntrada();
        enviarFormulario(gui, campo, valor);
        esperarSessao(gui);
        return gui;
    }

    private static ClienteJogoGUI novaEntrada() throws Exception {
        List<Window> existentes = edt(() -> List.of(Window.getWindows()));
        ClienteJogoGUI.main(new String[]{"127.0.0.1"});
        return edt(() -> {
            for (Window janela : Window.getWindows()) {
                if (janela instanceof ClienteJogoGUI gui && !existentes.contains(janela) && janela.isShowing()) {
                    return gui;
                }
            }
            throw new AssertionError("Tela de entrada não abriu");
        });
    }

    private static void enviarFormulario(ClienteJogoGUI gui, String campo, String valor) throws Exception {
        edt(() -> {
            var entrada = campo(gui, "entrada", EntradaJogo.class);
            if (campo.equals("tokenReconexao")) entrada.modoReconectar.doClick(0);
            encontrar(entrada, JTextField.class, campo).setText(valor);
            entrada.enviar.doClick(0);
            return null;
        });
    }

    private static void esperarSessao(ClienteJogoGUI gui) throws Exception {
        esperar(() -> edt(() -> campo(gui, "sessao", Sessao.class) != null), "Janela conectada");
    }

    private static void fechar(ClienteJogoGUI gui) throws Exception {
        edt(() -> {
            gui.dispatchEvent(new WindowEvent(gui, WindowEvent.WINDOW_CLOSING));
            return null;
        });
    }

    private static void verificarSemAcao(ClienteJogoGUI gui, String mensagem) throws Exception {
        if (campo(gui, "confirmar", JButton.class).isEnabled()) throw new AssertionError(mensagem);
        for (JButton casa : campo(gui, "casas", JButton[].class)) {
            if (casa.isEnabled()) throw new AssertionError("Tabuleiro deve ficar bloqueado durante a escolha");
        }
    }

    private static void escolher(ClienteJogoGUI gui) throws Exception {
        var confirmar = campo(gui, "confirmar", JButton.class);
        esperar(() -> edt(() -> {
            var botoes = campo(gui, "cartasFechadas", JButton[].class);
            if (!confirmar.isShowing() || !botoes[0].isEnabled()) return false;
            botoes[0].doClick();
            botoes[1].doClick();
            if (!confirmar.isEnabled()) return false;
            confirmar.doClick();
            return true;
        }), "Confirmar cartas fechadas");
    }

    private static void ler(ClienteJogoGUI gui) throws Exception {
        clicar(edt(() -> campo(gui, "sorteio", TelaSorteio.class).leitura), "Confirma leitura da mão");
    }

    @SuppressWarnings("unchecked")
    private static Map<Carta, JButton> botoesCartas(ClienteJogoGUI gui) throws Exception {
        return campo(gui, "botoesCartas", Map.class);
    }

    private static void indicar(ClienteJogoGUI gui, int posicao, boolean entrar, boolean teclado) throws Exception {
        var casa = campo(gui, "casas", JButton[].class)[posicao];
        if (teclado) {
            var evento = new java.awt.event.FocusEvent(casa, entrar
                    ? java.awt.event.FocusEvent.FOCUS_GAINED : java.awt.event.FocusEvent.FOCUS_LOST);
            for (var listener : casa.getFocusListeners()) {
                if (entrar) listener.focusGained(evento);
                else listener.focusLost(evento);
            }
        } else {
            int id = entrar ? java.awt.event.MouseEvent.MOUSE_ENTERED : java.awt.event.MouseEvent.MOUSE_EXITED;
            casa.dispatchEvent(new java.awt.event.MouseEvent(casa, id, System.currentTimeMillis(), 0, 5, 5, 0, false));
        }
    }

    private static void exigirDescricao(ClienteJogoGUI gui, int casa, String trecho, boolean esperado) throws Exception {
        String descricao = campo(gui, "casas", JButton[].class)[casa].getAccessibleContext().getAccessibleName();
        if (descricao.contains(trecho) != esperado) throw new AssertionError("Descrição inesperada: " + descricao);
    }

    private static String textoTurno(ClienteJogoGUI gui) throws Exception {
        return campo(campo(gui, "faixaPartida", FaixaPartida.class), "turno", JLabel.class).getText();
    }

    private static String textoAcao(ClienteJogoGUI gui) throws Exception {
        return campo(campo(gui, "faixaPartida", FaixaPartida.class), "acao", JLabel.class).getText();
    }

    private static void verificarQuadrosDaCarta(EstadoJogo antes, EstadoJogo depois, EstadoJogo incompleto) {
        var uso = depois.historico().getLast();
        var efeito = EfeitoHabilidade.acompanhar(uso, antes, depois);
        if (!efeito.corresponde(depois)) throw new AssertionError("Evento com transição completa habilita o efeito");
        switch (uso.carta()) {
            case REMOVER, TROCA, RECUO -> {
                if (efeito.pecaOrigem() != antes.tabuleiro()[uso.origem()]) {
                    throw new AssertionError("A peça animada deve vir do snapshot anterior");
                }
            }
            default -> { }
        }
        if (EfeitoHabilidade.acompanhar(uso, incompleto, depois).corresponde(depois)) {
            throw new AssertionError("Sem os quadros intermediários, use apenas o destaque");
        }
    }

    private static AvisoHabilidade aviso(ClienteJogoGUI gui) throws Exception {
        return campo(gui, "avisoHabilidade", AvisoHabilidade.class);
    }

    private static void verificarAvisos(ClienteJogoGUI autor, ClienteJogoGUI adversario, Carta carta) throws Exception {
        esperar(() -> edt(() -> {
            var primeiro = aviso(autor).avisoAtual();
            var segundo = aviso(adversario).avisoAtual();
            return primeiro != null && primeiro.equals(segundo) && primeiro.carta() == carta;
        }), "Os dois jogadores recebem o mesmo aviso confirmado");
    }

    private static void jogarDuranteAviso(ClienteJogoGUI gui, int casa) throws Exception {
        esperar(() -> edt(() -> {
            JButton botao = campo(gui, "casas", JButton[].class)[casa];
            if (!botao.isEnabled() || aviso(gui).avisoAtual() == null) return false;
            botao.scrollRectToVisible(new java.awt.Rectangle(botao.getSize()));
            var camada = (JLayer<?>) SwingUtilities.getAncestorOfClass(JLayer.class, botao);
            var ponto = SwingUtilities.convertPoint(botao, botao.getWidth() / 2, botao.getHeight() / 2, camada);
            if (camada.getLayerEventMask() != 0 || !camada.getVisibleRect().contains(ponto)
                    || SwingUtilities.getDeepestComponentAt(camada, ponto.x, ponto.y) != botao) {
                throw new AssertionError("O aviso não deve interceptar a casa nem o teclado");
            }
            botao.doClick(0);
            return true;
        }), "É possível jogar enquanto o aviso está ativo");
    }

    private static void jogar(ClienteJogoGUI gui, int casa) throws Exception {
        clicar(campo(gui, "casas", JButton[].class)[casa], "Casa " + casa);
    }

    private static void clicar(JButton botao, String descricao) throws Exception {
        esperar(() -> edt(() -> {
            if (!botao.isEnabled()) return false;
            botao.doClick();
            return true;
        }), descricao);
    }

    private static <T> T edt(Callable<T> acao) throws Exception {
        var tarefa = new FutureTask<>(acao);
        SwingUtilities.invokeAndWait(tarefa);
        return tarefa.get();
    }

    private static void esperar(Callable<Boolean> condicao, String descricao) throws Exception {
        long limite = System.nanoTime() + 8_000_000_000L;
        do {
            if (condicao.call()) return;
            Thread.sleep(50);
        } while (System.nanoTime() < limite);
        throw new AssertionError(descricao);
    }

    private static <T> T campo(Object gui, String nome, Class<T> tipo) throws Exception {
        Field campo = gui.getClass().getDeclaredField(nome);
        campo.setAccessible(true);
        return tipo.cast(campo.get(gui));
    }

    private static <T extends Component> T encontrar(Component componente, Class<T> tipo, String nome) {
        if (tipo.isInstance(componente) && (nome == null || nome.equals(componente.getName()))) {
            return tipo.cast(componente);
        }
        if (componente instanceof Container container) {
            for (Component filho : container.getComponents()) {
                T resultado = encontrar(filho, tipo, nome);
                if (resultado != null) return resultado;
            }
        }
        return null;
    }
}
