package client;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.EstadoJogo.Fase;
import interfaces.IJogo;
import server.JogoServant;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.lang.reflect.Field;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.swing.*;

public final class GuiTest {
    public static void main(String[] args) throws Exception {
        var registry = LocateRegistry.createRegistry(1099);
        try (var servente = new JogoServant()) {
            registry.rebind("JogoService", servente);
            var remoto = (IJogo) LocateRegistry.getRegistry("127.0.0.1", 1099).lookup("JogoService");
            ClienteJogoGUI x = entrar("Jogador X");
            ClienteJogoGUI o = entrar("Jogador O");
            String tokenX = edt(() -> campo(x, "token", JTextField.class).getText());
            String tokenO = edt(() -> campo(o, "token", JTextField.class).getText());
            esperar(() -> edt(() -> campo(x, "oferta", JList.class).isShowing()), "Oferta antes da seleção");
            edt(() -> {
                var oferta = campo(x, "oferta", JList.class);
                oferta.setSelectedIndex(0);
                verificarSemAcao(x, "Uma carta não pode ser confirmada");
                oferta.setSelectedIndices(new int[]{0, 1, 2});
                verificarSemAcao(x, "Três cartas não podem ser confirmadas");
                return null;
            });
            escolher(x, null);
            escolher(o, null);

            ClienteJogoGUI primeiro = remoto.obterEstado(tokenX).turno() == 1 ? x : o;
            ClienteJogoGUI segundo = primeiro == x ? o : x;
            esperar(() -> edt(() -> campo(primeiro, "casas", JButton[].class)[0].isEnabled()),
                    "Primeiro jogador liberado após as duas escolhas");
            edt(() -> {
                if (campo(segundo, "casas", JButton[].class)[0].isEnabled()
                        || campo(primeiro, "modo", JComboBox.class).isEnabled()
                        || campo(primeiro, "dupla", JButton.class).isEnabled()) {
                    throw new AssertionError("Jogadas fora de turno e cartas na abertura devem ficar bloqueadas");
                }
                return null;
            });
            for (int casa : new int[]{0, 3, 1, 4, 2}) jogar(casa < 3 ? primeiro : segundo, casa);
            esperar(() -> edt(() -> campo(primeiro, "status", JLabel.class).getText().equals("Você venceu")),
                    "Tela de vitória");
            esperar(() -> edt(() -> campo(segundo, "status", JLabel.class).getText().equals("Você perdeu")),
                    "Tela de derrota");
            clicar(campo(primeiro, "revanche", JButton.class), "Pedido de revanche");
            clicar(campo(segundo, "revanche", JButton.class), "Aceite de revanche");
            esperar(() -> remoto.obterEstado(tokenX).fase() == Fase.ESCOLHA, "Nova seleção após revanche");
            if (remoto.obterEstado(tokenX).turno() == (primeiro == x ? 1 : 2)) {
                throw new AssertionError("O perdedor deve iniciar a revanche");
            }

            fechar(x);
            ClienteJogoGUI reconectado = abrir(tokenX);
            esperar(() -> edt(() -> tokenX.equals(campo(reconectado, "token", JTextField.class).getText())),
                    "Reconexão mantém a sessão e o token");
            ClienteJogoGUI abreRevanche = segundo == x ? reconectado : o;
            ClienteJogoGUI outro = abreRevanche == o ? reconectado : o;
            String tokenInicial = abreRevanche == o ? tokenO : tokenX;
            EstadoJogo selecao = remoto.obterEstado(tokenInicial);
            Carta escolha = selecao.oferta().contains(Carta.REMOVER) ? Carta.REMOVER : Carta.BLOQUEIO;
            escolher(abreRevanche, escolha);
            escolher(outro, null);
            esperar(() -> remoto.obterEstado(tokenX).fase() == Fase.JOGANDO, "Revanche começou");
            for (int casa : new int[]{0, 1, 2, 3, 7, 8}) {
                jogar(casa == 0 || casa == 2 || casa == 7 ? abreRevanche : outro, casa);
            }
            String tokenOutro = abreRevanche == o ? tokenX : tokenO;
            if (remoto.obterEstado(tokenOutro).mao().size() != 2) throw new AssertionError("Mão do adversário");
            var modo = campo(abreRevanche, "modo", JComboBox.class);
            esperar(() -> edt(() -> {
                if (!modo.isEnabled()) return false;
                modo.setSelectedItem(escolha);
                return true;
            }), "Cartas liberadas no seletor");
            int alvo = escolha == Carta.REMOVER ? 1 : 4;
            jogar(abreRevanche, alvo);
            esperar(() -> edt(() -> campo(outro, "historico", JTextArea.class).getText().contains(escolha.name())),
                    "Carta aplicada e revelada ao adversário");
            var finalDaAcao = remoto.obterEstado(tokenOutro);
            if (finalDaAcao.cartasAdversarias() != 1
                    || (escolha == Carta.REMOVER ? finalDaAcao.tabuleiro()[alvo] != '-'
                    : finalDaAcao.bloqueios()[alvo] != finalDaAcao.jogadorId())) {
                throw new AssertionError("Efeito da carta e contagem pública");
            }
            System.out.println("GuiTest: seleção, dois jogadores, vitória, revanche, reconexão e carta aprovados.");
        } finally {
            edt(() -> {
                for (Window janela : Window.getWindows()) janela.dispose();
                return null;
            });
            UnicastRemoteObject.unexportObject(registry, true);
        }
    }

    private static ClienteJogoGUI entrar(String nome) throws Exception {
        List<Window> existentes = edt(() -> List.of(Window.getWindows()));
        ClienteJogoGUI.main(new String[]{"127.0.0.1"});
        esperar(() -> edt(() -> {
            for (Window janela : Window.getWindows()) {
                if (janela instanceof JDialog dialogo && dialogo.isShowing()
                        && dialogo.getTitle().equals("Entrar no Jogo da Velha")) {
                    var painel = encontrar(dialogo, JOptionPane.class);
                    painel.setInputValue(nome);
                    painel.setValue(JOptionPane.OK_OPTION);
                    return true;
                }
            }
            return false;
        }), "Diálogo de entrada");
        return novaJanela(existentes);
    }

    private static ClienteJogoGUI abrir(String token) throws Exception {
        List<Window> existentes = edt(() -> List.of(Window.getWindows()));
        ClienteJogoGUI.main(new String[]{"127.0.0.1", token});
        return novaJanela(existentes);
    }

    private static ClienteJogoGUI novaJanela(List<Window> existentes) throws Exception {
        esperar(() -> edt(() -> localizarJanela(existentes) != null), "Janela conectada");
        return edt(() -> localizarJanela(existentes));
    }

    private static ClienteJogoGUI localizarJanela(List<Window> existentes) throws Exception {
        for (Window janela : Window.getWindows()) {
            if (janela instanceof ClienteJogoGUI gui && !existentes.contains(janela) && janela.isShowing()
                    && !campo(gui, "token", JTextField.class).getText().isEmpty()) return gui;
        }
        return null;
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

    private static void escolher(ClienteJogoGUI gui, Carta preferida) throws Exception {
        var confirmar = campo(gui, "confirmar", JButton.class);
        var oferta = campo(gui, "oferta", JList.class);
        esperar(() -> edt(() -> {
            if (!oferta.isShowing() || oferta.getModel().getSize() != 4) return false;
            int preferidaIndice = 0;
            if (preferida != null) {
                while (oferta.getModel().getElementAt(preferidaIndice) != preferida) preferidaIndice++;
            }
            oferta.setSelectedIndices(new int[]{preferidaIndice, preferidaIndice == 0 ? 1 : 0});
            if (!confirmar.isEnabled()) return false;
            confirmar.doClick();
            return true;
        }), "Confirmar cartas");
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

    private static <T> T campo(ClienteJogoGUI gui, String nome, Class<T> tipo) throws Exception {
        Field campo = ClienteJogoGUI.class.getDeclaredField(nome);
        campo.setAccessible(true);
        return tipo.cast(campo.get(gui));
    }

    private static <T extends Component> T encontrar(Component componente, Class<T> tipo) {
        if (tipo.isInstance(componente)) return tipo.cast(componente);
        if (componente instanceof Container container) {
            for (Component filho : container.getComponents()) {
                T resultado = encontrar(filho, tipo);
                if (resultado != null) return resultado;
            }
        }
        return null;
    }
}
