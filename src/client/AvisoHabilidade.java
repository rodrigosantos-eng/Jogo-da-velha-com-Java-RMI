package client;

import interfaces.EstadoJogo.UsoCarta;

import javax.swing.*;
import javax.swing.plaf.LayerUI;
import java.awt.*;
import java.util.ArrayDeque;
import java.util.List;
import java.util.function.BooleanSupplier;

import static client.EstiloJogo.*;

/** Feedback desenhado no tabuleiro, sem componentes interativos sobre as casas. */
final class AvisoHabilidade extends LayerUI<JPanel> {
    private static final long serialVersionUID = 1L;
    private static final long ENTRADA_MS = 150;
    private static final long LEITURA_MS = 700;
    private static final long SAIDA_MS = 200;
    private static final long TOTAL_MS = ENTRADA_MS + LEITURA_MS + SAIDA_MS;
    private final transient BooleanSupplier movimentoReduzido;
    private final transient ArrayDeque<UsoCarta> fila = new ArrayDeque<>();
    private final Timer timer = new Timer(16, e -> atualizar());
    private transient JComponent camada;
    private UsoCarta atual;
    private long inicio;
    private int rodada = -1;
    private int vistos;

    AvisoHabilidade(BooleanSupplier movimentoReduzido) {
        this.movimentoReduzido = movimentoReduzido;
    }

    @Override public void installUI(JComponent componente) {
        super.installUI(componente);
        camada = componente;
    }

    @Override public void uninstallUI(JComponent componente) {
        encerrar();
        camada = null;
        super.uninstallUI(componente);
    }

    void receber(int novaRodada, List<UsoCarta> historico) {
        if (rodada != novaRodada) {
            boolean jaConectado = rodada != -1;
            encerrar();
            rodada = novaRodada;
            vistos = jaConectado ? 0 : historico.size();
        }
        for (; vistos < historico.size(); vistos++) fila.add(historico.get(vistos));
        if (atual == null && !fila.isEmpty()) proximo();
    }

    UsoCarta avisoAtual() {
        return atual;
    }

    void encerrar() {
        timer.stop();
        fila.clear();
        atual = null;
        if (camada != null) camada.repaint();
    }

    private void proximo() {
        atual = fila.poll();
        inicio = System.nanoTime();
        if (atual == null) timer.stop();
        else timer.start();
        if (camada != null) camada.repaint();
    }

    private void atualizar() {
        if (decorridoMs() >= TOTAL_MS) proximo();
        else if (camada != null) camada.repaint();
    }

    private double decorridoMs() {
        return (System.nanoTime() - inicio) / 1_000_000.0;
    }

    @Override public void paint(Graphics graphics, JComponent componente) {
        super.paint(graphics, componente);
        if (atual == null || !(componente instanceof JLayer<?> layer)
                || !(layer.getView() instanceof JPanel tabuleiro)) return;
        Rectangle visivel = layer.getVisibleRect();
        if (visivel.width < 20 || visivel.height < 20) return;

        Graphics2D g = (Graphics2D) graphics.create();
        g.clip(visivel);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double tempo = decorridoMs();
        double entrada = suavizar(Math.clamp(tempo / ENTRADA_MS, 0, 1));
        double saida = suavizar(Math.clamp((TOTAL_MS - tempo) / SAIDA_MS, 0, 1));
        boolean reduzido = movimentoReduzido.getAsBoolean();
        float opacidade = reduzido ? 1f : (float) (entrada * saida);
        g.setComposite(AlphaComposite.SrcOver.derive(opacidade));

        Color cor = atual.jogadorId() == 1 ? X : O;
        destacar(g, layer, tabuleiro, atual.origem(), cor);
        destacar(g, layer, tabuleiro, atual.destino(), cor);
        desenharAviso(g, visivel, cor, reduzido ? 1 : 0.90 + 0.10 * entrada);
        g.dispose();
    }

    private static double suavizar(double progresso) {
        return progresso * progresso * (3 - 2 * progresso);
    }

    private static void destacar(Graphics2D g, JLayer<?> camada, JPanel tabuleiro, int posicao, Color cor) {
        if (posicao < 0 || posicao >= tabuleiro.getComponentCount()) return;
        Rectangle casa = SwingUtilities.convertRectangle(tabuleiro, tabuleiro.getComponent(posicao).getBounds(), camada);
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 50));
        g.fillRoundRect(casa.x + 3, casa.y + 3, casa.width - 6, casa.height - 6, 16, 16);
        g.setStroke(new BasicStroke(2.5f));
        g.setColor(cor);
        g.drawRoundRect(casa.x + 3, casa.y + 3, casa.width - 7, casa.height - 7, 16, 16);
    }

    private void desenharAviso(Graphics2D g, Rectangle visivel, Color cor, double escala) {
        String autor = Apresentacao.jogador(atual.jogadorId());
        String acao = " usou " + ClienteJogoGUI.nomeCarta(atual.carta());
        int tamanho = 20;
        g.setFont(fonte(tamanho, Font.BOLD));
        while (tamanho > 10 && g.getFontMetrics().stringWidth(autor + acao) + 32 > visivel.width - 12) {
            g.setFont(fonte(--tamanho, Font.BOLD));
        }
        FontMetrics medidas = g.getFontMetrics();
        int largura = Math.min(visivel.width - 8, medidas.stringWidth(autor + acao) + 32);
        int altura = Math.min(visivel.height - 4, medidas.getHeight() + 18);
        g.translate(visivel.getCenterX(), visivel.getCenterY());
        g.scale(escala, escala);
        int x = -largura / 2;
        int y = -altura / 2;
        g.setColor(new Color(12, 20, 34, 240));
        g.fillRoundRect(x, y, largura, altura, 18, 18);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(cor);
        g.drawRoundRect(x, y, largura, altura, 18, 18);
        g.clipRect(x + 5, y, largura - 10, altura);
        int linha = (medidas.getAscent() - medidas.getDescent()) / 2;
        int textoX = -medidas.stringWidth(autor + acao) / 2;
        g.drawString(autor, textoX, linha);
        g.setColor(TEXTO);
        g.drawString(acao, textoX + medidas.stringWidth(autor), linha);
    }
}
