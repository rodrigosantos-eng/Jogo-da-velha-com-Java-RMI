package client;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

final class EstiloJogo {
    static final Color FUNDO = new Color(12, 20, 34);
    static final Color PAINEL = new Color(22, 34, 53);
    static final Color SUPERFICIE = new Color(31, 47, 69);
    static final Color BORDA = new Color(56, 76, 102);
    static final Color TEXTO = new Color(243, 248, 255);
    static final Color SECUNDARIO = new Color(174, 190, 211);
    static final Color X = new Color(102, 227, 202);
    static final Color O = new Color(255, 172, 137);
    static final Color ALERTA = new Color(255, 192, 111);

    private EstiloJogo() {}

    static Font fonte(int tamanho, int peso) {
        return new Font(Font.SANS_SERIF, peso, tamanho);
    }

    static JLabel rotulo(String texto, int tamanho, int peso, Color cor) {
        JLabel label = new JLabel(texto);
        label.setFont(fonte(tamanho, peso));
        label.setForeground(cor);
        return label;
    }

    static JPanel coluna() {
        JPanel painel = new JPanel();
        painel.setOpaque(false);
        painel.setLayout(new BoxLayout(painel, BoxLayout.Y_AXIS));
        return painel;
    }

    static JPanel painel(int margem) {
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBackground(PAINEL);
        painel.setBorder(new EmptyBorder(margem, margem, margem, margem));
        return painel;
    }

    static class Botao extends JButton {
        private static final long serialVersionUID = 1L;
        private final boolean principal;

        Botao(String texto, boolean principal) {
            super(texto);
            this.principal = principal;
            setFont(fonte(13, Font.BOLD));
            setBorder(new EmptyBorder(8, 12, 8, 12));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean destaque = isSelected();
            Color fundo = destaque ? new Color(22, 69, 68) : SUPERFICIE;
            if (isEnabled() && principal) fundo = X;
            if (isEnabled() && getModel().isRollover()) fundo = fundo.brighter();
            g.setColor(fundo);
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 13, 13);
            g.setColor(destaque || isFocusOwner() ? X : BORDA);
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 13, 13);
            g.setColor(isEnabled() && principal ? FUNDO : isEnabled() ? TEXTO : SECUNDARIO);
            g.setFont(getFont());
            FontMetrics fonte = g.getFontMetrics();
            int x = getHorizontalAlignment() == SwingConstants.LEFT ? 12 : (getWidth() - fonte.stringWidth(getText())) / 2;
            g.drawString(getText(), x, (getHeight() - fonte.getHeight()) / 2 + fonte.getAscent());
            g.dispose();
        }
    }
}
