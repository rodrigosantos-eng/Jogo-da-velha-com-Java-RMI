package client;

import interfaces.Carta;
import javax.swing.JComponent;
import java.awt.*;

import static client.EstiloJogo.*;

/** Exemplo visual local. O tabuleiro da partida chega pelo servidor. */
final class DemonstracaoCarta extends JComponent {
    private static final long serialVersionUID = 1L;
    private Carta carta = Carta.REMOVER;
    private float progresso = 1;

    DemonstracaoCarta() {
        setPreferredSize(new Dimension(160, 138));
    }

    void mostrar(Carta carta, float progresso) {
        this.carta = carta;
        this.progresso = progresso;
        repaint();
    }

    static Color cor(Carta carta) {
        return switch (carta) {
            case REMOVER -> O;
            case BLOQUEIO -> ALERTA;
            case ESCUDO -> X;
            case RECUO -> new Color(118, 219, 238);
            case RENOVAR -> new Color(242, 164, 207);
            case TROCA -> new Color(192, 169, 255);
            case JOGADA_DUPLA -> new Color(135, 196, 255);
        };
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int lado = Math.max(1, Math.min(getWidth(), getHeight()) / 3 - 5);
        int passo = lado + 5;
        int esquerda = (getWidth() - (passo * 3 - 5)) / 2;
        int topo = (getHeight() - (passo * 3 - 5)) / 2;
        float transicao = Math.clamp((progresso - 0.27f) / 0.36f, 0, 1);
        for (int i = 0; i < 9; i++) {
            int x = esquerda + i % 3 * passo;
            int y = topo + i / 3 * passo;
            boolean alvo = i == 4 || (i == 0 && (carta == Carta.TROCA || carta == Carta.RECUO))
                    || (i == 8 && carta == Carta.JOGADA_DUPLA);
            g.setColor(alvo ? cor(carta).darker().darker() : PAINEL);
            g.fillRoundRect(x, y, lado, lado, 10, 10);
            g.setColor(alvo ? cor(carta) : BORDA);
            g.drawRoundRect(x, y, lado, lado, 10, 10);
        }

        switch (carta) {
            case REMOVER -> marca(g, "O", esquerda, topo, passo, lado, 4, 1 - transicao);
            case BLOQUEIO -> marca(g, "▣", esquerda, topo, passo, lado, 4, transicao);
            case ESCUDO -> {
                int margem = Math.max(1, lado / 8);
                g.setColor(new Color(102, 227, 202, (int) (220 * transicao)));
                g.setStroke(new BasicStroke(2));
                g.drawRoundRect(esquerda + passo + margem, topo + passo + margem,
                        lado - 2 * margem, lado - 2 * margem, 10, 10);
                marca(g, "X", esquerda, topo, passo, lado, 4, 1);
            }
            case RENOVAR -> {
                marca(g, "X", esquerda, topo, passo, lado, 4, 1);
                marca(g, transicao < 0.5 ? "1" : "3", esquerda, topo - passo / 4, passo, lado, 5, 1);
            }
            case RECUO -> marca(g, "X", esquerda - (int) (passo * transicao),
                    topo - (int) (passo * transicao), passo, lado, 4, 1);
            case TROCA -> {
                marca(g, "X", esquerda + (int) (passo * transicao), topo + (int) (passo * transicao),
                        passo, lado, 0, 1);
                marca(g, "O", esquerda - (int) (passo * transicao), topo - (int) (passo * transicao),
                        passo, lado, 4, 1);
            }
            case JOGADA_DUPLA -> {
                marca(g, "X", esquerda, topo, passo, lado, 4, transicao);
                marca(g, "X", esquerda, topo, passo, lado, 8, Math.clamp((progresso - 0.6f) / 0.3f, 0, 1));
            }
        }
        g.dispose();
    }

    private void marca(Graphics2D g, String texto, int esquerda, int topo, int passo, int lado,
                       int casa, float opacidade) {
        Color cor = texto.equals("O") ? O : texto.equals("X") ? X : cor(carta);
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int) (255 * opacidade)));
        g.setFont(fonte(Math.max(10, lado / 2), Font.BOLD));
        FontMetrics medidas = g.getFontMetrics();
        g.drawString(texto, esquerda + casa % 3 * passo + (lado - medidas.stringWidth(texto)) / 2,
                topo + casa / 3 * passo + (lado - medidas.getHeight()) / 2 + medidas.getAscent());
    }
}
