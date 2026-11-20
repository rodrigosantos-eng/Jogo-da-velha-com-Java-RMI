package client;

import interfaces.Carta;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.List;

import static client.EstiloJogo.*;

/** Animações locais. A mão é montada somente com a resposta autenticada do servidor. */
final class TelaSorteio extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int EMBARALHAMENTO_MS = 800;
    private static final int VIRADA_MS = 300;
    private static final int INTERVALO_MS = 100;

    final Botao[] versos = new Botao[4];
    final Botao confirmar = new Botao("Confirmar · 0/2", true);
    final Botao leitura = new Botao("Já li minhas habilidades", true);
    final Botao guia = new Botao("Ver guia das habilidades", false);
    private final JCheckBox movimentoReduzido = new JCheckBox("Movimento reduzido");
    private final JLabel orientacao = rotulo("", 13, Font.PLAIN, SECUNDARIO);
    private final JPanel cartas = new JPanel(new CardLayout());
    private final JPanel mao = new JPanel(new GridLayout(0, 1, 0, 7));
    private final JPanel grade = new JPanel(new GridLayout(2, 2, 8, 8)) {
        private static final long serialVersionUID = 1L;
        @Override protected void paintChildren(Graphics graphics) {
            if (!embaralhando()) {
                super.paintChildren(graphics);
                return;
            }
            double p = suavizar(progresso(EMBARALHAMENTO_MS, 0));
            for (int i = 0; i < versos.length; i++) {
                Rectangle alvo = versos[p < 0.5 ? (i + 1) % versos.length : i].getBounds();
                double centroX = (getWidth() - alvo.width) / 2.0;
                double centroY = (getHeight() - alvo.height) / 2.0;
                double afastamento = Math.abs(2 * p - 1);
                double angulo = i * Math.PI / 2 + 2 * Math.PI * p;
                double arco = Math.sin(Math.PI * p);
                int x = (int) (centroX + (alvo.x - centroX) * afastamento + Math.cos(angulo) * 38 * arco);
                int y = (int) (centroY + (alvo.y - centroY) * afastamento + Math.sin(angulo) * 26 * arco);
                Graphics2D g = (Graphics2D) graphics.create(x, y, alvo.width, alvo.height);
                desenharVerso(g, alvo.width, alvo.height);
                g.dispose();
            }
        }
    };
    private final Timer quadros = new Timer(16, e -> atualizarQuadro());
    private final transient Runnable aoMudar;
    private long inicio;
    private int duracao;
    private boolean revelando;

    TelaSorteio(Runnable aoMudar) {
        super(new BorderLayout(0, 10));
        this.aoMudar = aoMudar;
        setOpaque(false);
        JPanel topo = coluna();
        topo.add(rotulo("Sorteio de habilidades", 20, Font.BOLD, TEXTO));
        topo.add(orientacao);
        movimentoReduzido.setOpaque(false);
        movimentoReduzido.setForeground(SECUNDARIO);
        movimentoReduzido.addActionListener(e -> {
            if (movimentoReduzido.isSelected()) finalizarAnimacao();
        });
        topo.add(movimentoReduzido);
        add(topo, BorderLayout.NORTH);

        grade.setOpaque(false);
        for (int i = 0; i < versos.length; i++) {
            Botao verso = new Botao("◆  Carta " + (i + 1), false);
            verso.setPreferredSize(new Dimension(140, 66));
            verso.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "selecionarCarta");
            verso.getActionMap().put("selecionarCarta", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent evento) {
                    if (verso.isEnabled()) verso.doClick(0);
                }
            });
            versos[i] = verso;
            grade.add(verso);
        }
        mao.setOpaque(false);
        cartas.setOpaque(false);
        cartas.add(grade, "versos");
        cartas.add(mao, "mao");
        add(cartas, BorderLayout.CENTER);

        JPanel acoes = coluna();
        acoes.add(confirmar);
        acoes.add(leitura);
        add(acoes, BorderLayout.SOUTH);
    }

    private static void desenharVerso(Graphics2D g, int largura, int altura) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(SUPERFICIE);
        g.fillRoundRect(0, 0, largura - 1, altura - 1, 14, 14);
        g.setColor(BORDA);
        g.drawRoundRect(0, 0, largura - 1, altura - 1, 14, 14);
        g.setColor(X);
        g.setFont(fonte(24, Font.BOLD));
        g.drawString("◆", largura / 2 - 10, altura / 2 + 8);
    }

    void preparar() {
        ((CardLayout) cartas.getLayout()).show(cartas, "versos");
        mao.removeAll();
        iniciar(EMBARALHAMENTO_MS, false);
    }

    void revelar(List<Carta> maoConfirmada) {
        mao.removeAll();
        for (int i = 0; i < maoConfirmada.size(); i++) mao.add(new Frente(maoConfirmada.get(i), i));
        ((CardLayout) cartas.getLayout()).show(cartas, "mao");
        iniciar(2 * VIRADA_MS + INTERVALO_MS, true);
    }

    boolean movimentoReduzido() { return movimentoReduzido.isSelected(); }

    boolean embaralhando() { return quadros.isRunning() && !revelando; }
    boolean revelando() { return quadros.isRunning() && revelando; }

    void orientar(String mensagem) {
        orientacao.setText(mensagem);
    }

    private void iniciar(int milissegundos, boolean revelar) {
        quadros.stop();
        duracao = milissegundos;
        revelando = revelar;
        inicio = System.nanoTime();
        if (!movimentoReduzido.isSelected()) quadros.start();
        repaint();
    }

    void interromper() { quadros.stop(); }

    private void atualizarQuadro() {
        if (progresso(duracao, 0) >= 1) finalizarAnimacao();
        else repaint();
    }

    private void finalizarAnimacao() {
        if (!quadros.isRunning()) return;
        interromper();
        repaint();
        aoMudar.run();
    }

    private double progresso(int milissegundos, int atraso) {
        double decorrido = (System.nanoTime() - inicio) / 1_000_000.0 - atraso;
        return Math.clamp(decorrido / milissegundos, 0, 1);
    }

    private static double suavizar(double t) {
        return t * t * (3 - 2 * t);
    }

    @Override public void removeNotify() {
        interromper();
        super.removeNotify();
    }

    private final class Frente extends JPanel {
        private static final long serialVersionUID = 1L;
        private final int ordem;

        Frente(Carta carta, int ordem) {
            super(new BorderLayout(0, 4));
            this.ordem = ordem;
            setOpaque(false);
            setBorder(new EmptyBorder(10, 12, 10, 12));
            add(rotulo((ordem + 1) + "ª habilidade · " + ClienteJogoGUI.nomeCarta(carta), 15, Font.BOLD,
                    DemonstracaoCarta.cor(carta)), BorderLayout.NORTH);
            JTextArea explicacao = new JTextArea(ClienteJogoGUI.efeitoCarta(carta) + "\n" + ClienteJogoGUI.quandoUsar(carta), 4, 20);
            explicacao.setLineWrap(true);
            explicacao.setWrapStyleWord(true);
            explicacao.setEditable(false);
            explicacao.setOpaque(false);
            explicacao.setFont(fonte(12, Font.PLAIN));
            explicacao.setForeground(TEXTO);
            add(explicacao, BorderLayout.CENTER);
        }

        @Override public void paint(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            double p = revelando() ? progresso(VIRADA_MS, ordem * (VIRADA_MS + INTERVALO_MS)) : 1;
            double largura = Math.max(0.04, Math.abs(Math.cos(Math.PI * suavizar(p))));
            g.translate(getWidth() * (1 - largura) / 2, 0);
            g.scale(largura, 1);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(SUPERFICIE);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            if (p >= 0.5) {
                super.paint(g);
            } else {
                desenharVerso(g, getWidth(), getHeight());
            }
            g.dispose();
        }
    }
}
