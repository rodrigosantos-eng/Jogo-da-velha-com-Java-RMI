package client;

import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.event.*;
import java.util.function.Consumer;

import static client.EstiloJogo.*;

/** Casa acionável por mouse e teclado, com desenho independente do Look and Feel. */
final class CasaJogo extends javax.swing.JButton {
    private static final long serialVersionUID = 1L;
    private final int posicao;
    private char marca = '-';
    private char previa = '-';
    private boolean vaiSair;
    private boolean destino;
    private boolean movimentoSobreposto;
    private String descricaoBase;
    private int idade;
    private int escudo;
    private boolean bloqueada;
    private boolean vencedora;
    private final javax.swing.Timer animacao = new javax.swing.Timer(16, e -> animar());
    private long inicio;
    private long inicioClique;
    private float onda;
    private boolean chegada;
    private float pulso;

    CasaJogo(int posicao) {
        this.posicao = posicao;
        setPreferredSize(new Dimension(125, 105));
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        mostrar('-', 0, 0, false, false, false);
    }

    void mostrar(char marca, int idade, int escudo, boolean bloqueada, boolean vencedora, boolean origem) {
        if (this.marca != marca || this.escudo != escudo
                || this.bloqueada != bloqueada || this.vencedora != vencedora) {
            chegada = this.marca != marca && marca != '-';
            inicio = System.nanoTime();
            pulso = 1;
            animacao.restart();
        }
        this.marca = marca;
        this.idade = idade;
        this.escudo = escudo;
        this.bloqueada = bloqueada;
        this.vencedora = vencedora;
        setSelected(origem);
        descricaoBase = "Casa " + posicao + (marca == '-' ? ", vazia" : ", peça " + marca)
                + (idade == 1 ? ", mais antiga" : idade > 1 ? ", idade " + idade : "")
                + (escudo > 0 ? ", escudo por " + escudo + " turnos" : "")
                + (bloqueada ? ", bloqueada" : "");
        atualizarDescricao();
        repaint();
    }

    void aoIndicarCasa(Consumer<Boolean> indicar) {
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { indicar.accept(true); }
            @Override public void mouseExited(MouseEvent e) { indicar.accept(false); }
        });
        addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { indicar.accept(true); }
            @Override public void focusLost(FocusEvent e) { indicar.accept(false); }
        });
    }

    void mostrarPrevia(char previa, boolean vaiSair, boolean destino) {
        if (this.previa == previa && this.vaiSair == vaiSair && this.destino == destino) return;
        this.previa = previa;
        this.vaiSair = vaiSair;
        this.destino = destino;
        atualizarDescricao();
        repaint();
    }

    private void atualizarDescricao() {
        String descricao = descricaoBase + (vaiSair ? ", sai nesta jogada" : "")
                + (previa != '-' ? ", prévia de " + previa : "") + (destino ? ", destino válido" : "");
        getAccessibleContext().setAccessibleName(descricao);
        setToolTipText(descricao);
    }

    void desenharPecaNaCamada(boolean naCamada) {
        movimentoSobreposto = naCamada;
    }

    static void desenharMarca(Graphics2D g, char marca, double x, double y, double raio, float opacidade) {
        Color cor = marca == 'X' ? X : O;
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int) (255 * opacidade)));
        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (marca == 'O') g.draw(new java.awt.geom.Ellipse2D.Double(x - raio, y - raio, 2 * raio, 2 * raio));
        else {
            g.draw(new Line2D.Double(x - raio, y - raio, x + raio, y + raio));
            g.draw(new Line2D.Double(x - raio, y + raio, x + raio, y - raio));
        }
    }

    void reagirAoClique() {
        inicioClique = System.nanoTime();
        onda = 1;
        animacao.restart();
        repaint();
    }

    private void animar() {
        pulso = Math.max(0, 1 - (System.nanoTime() - inicio) / 320_000_000f);
        onda = Math.max(0, 1 - (System.nanoTime() - inicioClique) / 360_000_000f);
        repaint();
        if (pulso == 0 && onda == 0) animacao.stop();
    }

    @Override public void removeNotify() {
        animacao.stop();
        pulso = 0;
        onda = 0;
        super.removeNotify();
    }

    private void desenharOnda(Graphics2D g, Color cor, int largura, int altura, float intensidade) {
        int limite = Math.min(largura, altura);
        int raio = (int) (limite * (0.12 + (1 - intensidade) * 0.36));
        g.setStroke(new BasicStroke(2));
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int) (190 * intensidade)));
        int x = largura / 2;
        int y = altura / 2;
        g.drawOval(x - raio, y - raio, 2 * raio, 2 * raio);
        for (int i = 0; i < 6; i++) {
            double angulo = i * Math.PI / 3;
            int px = x + (int) ((raio + 4) * Math.cos(angulo));
            int py = y + (int) ((raio + 4) * Math.sin(angulo));
            g.fillOval(px - 1, py - 1, 3, 3);
        }
        g.setStroke(new BasicStroke(1));
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 1;
        int h = getHeight() - 1;
        boolean hover = isEnabled() && getModel().isRollover();
        Color cor = marca == 'X' ? X : O;
        Color fundo = vencedora || isSelected() || destino ? new Color(22, 69, 68) : hover ? new Color(39, 65, 87) : SUPERFICIE;
        g.setColor(fundo);
        g.fillRoundRect(0, 0, w, h, 18, 18);
        if (pulso > 0) {
            g.setColor(new Color(102, 227, 202, (int) (65 * pulso)));
            g.fillRoundRect(0, 0, w, h, 18, 18);
        }
        g.setColor(vaiSair ? ALERTA : vencedora || isSelected() || isFocusOwner() || isEnabled() ? X : BORDA);
        if (vaiSair) g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(1, 1, w - 2, h - 2, 18, 18);
        g.setStroke(new BasicStroke(1));
        g.setFont(fonte(12, Font.BOLD));
        g.setColor(SECUNDARIO);
        g.drawString(Integer.toString(posicao), 11, 18);
        if (onda > 0) desenharOnda(g, X, w, h, onda);
        if ((!movimentoSobreposto && marca != '-') || previa != '-') {
            if (marca != '-' && chegada && pulso > 0) desenharOnda(g, cor, w, h, pulso);
            double escala = marca != '-' && chegada ? 1 - 0.48 * pulso
                    + 0.28 * Math.sin((1 - pulso) * Math.PI) : 1;
            int raio = (int) (Math.min(w, h) / 5.0 * escala);
            int x = w / 2;
            int y = h / 2 - 2;
            desenharMarca(g, marca != '-' ? marca : previa, x, y, raio, marca != '-' ? 1 : 0.37f);
        }
        g.setColor(vaiSair || idade == 1 || bloqueada ? ALERTA : SECUNDARIO);
        String rodape = vaiSair ? "Sai nesta jogada" : bloqueada ? "Bloqueada" : idade == 1 ? "Mais antiga" : idade > 1 ? "Idade " + idade : "";
        if (g.getFontMetrics().stringWidth(rodape) > w - 18) g.setFont(fonte(10, Font.BOLD));
        g.drawString(rodape, 9, h - 9);
        g.setFont(fonte(12, Font.BOLD));
        if (escudo > 0) {
            String escudoTexto = "Escudo " + escudo;
            g.setColor(X);
            g.drawString(escudoTexto, w - g.getFontMetrics().stringWidth(escudoTexto) - 9, 18);
        }
        if (isFocusOwner()) {
            g.setColor(TEXTO);
            g.drawRoundRect(3, 3, w - 6, h - 6, 15, 15);
        }
        g.dispose();
    }
}
