package client;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.EstadoJogo.UsoCarta;

import javax.swing.*;
import javax.swing.plaf.LayerUI;
import java.awt.*;
import java.util.ArrayDeque;
import java.util.function.BooleanSupplier;

import static client.EstiloJogo.*;

/** Feedback desenhado no tabuleiro, sem componentes interativos sobre as casas. */
final class AvisoHabilidade extends LayerUI<JPanel> {
    private static final long serialVersionUID = 1L;
    private static final long EFEITO_MS = 300;
    private static final long ENTRADA_MS = 150;
    private static final long LEITURA_MS = 700;
    private static final long SAIDA_MS = 200;
    private static final long TOTAL_MS = ENTRADA_MS + LEITURA_MS + SAIDA_MS;
    private final transient BooleanSupplier movimentoReduzido;
    private final transient ArrayDeque<EfeitoHabilidade> fila = new ArrayDeque<>();
    private final Timer timer = new Timer(16, e -> atualizar());
    private transient JComponent camada;
    private transient EfeitoHabilidade atual;
    private transient EstadoJogo ultimoEstado;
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

    void receber(EstadoJogo novo) {
        var historico = novo.historico();
        if (rodada != novo.rodada()) {
            boolean jaConectado = rodada != -1;
            encerrar();
            rodada = novo.rodada();
            vistos = jaConectado ? 0 : historico.size();
        }
        for (; vistos < historico.size(); vistos++) {
            fila.add(EfeitoHabilidade.acompanhar(historico.get(vistos), ultimoEstado, novo));
        }
        ultimoEstado = novo;
        if (atual == null && !fila.isEmpty()) proximo();
    }

    UsoCarta avisoAtual() {
        return atual == null ? null : atual.uso();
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
        if (atual == null || !(componente instanceof JLayer<?> layer)
                || !(layer.getView() instanceof JPanel tabuleiro)) {
            super.paint(graphics, componente);
            return;
        }
        UsoCarta uso = atual.uso();
        double tempo = decorridoMs();
        boolean reduzido = movimentoReduzido.getAsBoolean();
        boolean efeito = !reduzido && tempo < EFEITO_MS && atual.corresponde(ultimoEstado);
        boolean mover = efeito && atual.desloca();
        try {
            if (mover) ocultarMarcas(tabuleiro, uso, true);
            super.paint(graphics, componente);
        } finally {
            if (mover) ocultarMarcas(tabuleiro, uso, false);
        }

        Rectangle visivel = layer.getVisibleRect();
        if (visivel.width < 20 || visivel.height < 20) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.clip(visivel);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double entrada = suavizar(Math.clamp(tempo / ENTRADA_MS, 0, 1));
        double saida = suavizar(Math.clamp((TOTAL_MS - tempo) / SAIDA_MS, 0, 1));
        float opacidade = reduzido ? 1f : (float) (entrada * saida);
        g.setComposite(AlphaComposite.SrcOver.derive(opacidade));

        Color cor = uso.jogadorId() == 1 ? X : O;
        destacar(g, layer, tabuleiro, uso.origem(), cor);
        destacar(g, layer, tabuleiro, uso.destino(), cor);
        if (efeito) {
            var desenho = (Graphics2D) g.create();
            desenho.setComposite(AlphaComposite.SrcOver);
            desenharEfeito(desenho, layer, tabuleiro, suavizar(tempo / EFEITO_MS), cor);
            desenho.dispose();
        }
        desenharAviso(g, visivel, cor, reduzido ? 1 : 0.90 + 0.10 * entrada);
        g.dispose();
    }

    private static void ocultarMarcas(JPanel tabuleiro, UsoCarta uso, boolean ocultar) {
        ((CasaJogo) tabuleiro.getComponent(uso.origem())).desenharPecaNaCamada(ocultar);
        ((CasaJogo) tabuleiro.getComponent(uso.destino())).desenharPecaNaCamada(ocultar);
    }

    private void desenharEfeito(Graphics2D g, JLayer<?> layer, JPanel tabuleiro, double p, Color cor) {
        UsoCarta uso = atual.uso();
        if (uso.carta() == Carta.JOGADA_DUPLA) return;
        Rectangle origem = limites(layer, tabuleiro, uso.origem());
        double raio = Math.min(origem.width, origem.height) / 5.0;
        g.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (uso.carta()) {
            case REMOVER -> CasaJogo.desenharMarca(g, atual.pecaOrigem(), origem.getCenterX(),
                    origem.getCenterY() - 2, raio * (1 - p * 0.45), (float) (1 - p));
            case BLOQUEIO -> {
                int margem = (int) Math.round(4 + (1 - p) * Math.min(origem.width, origem.height) / 4);
                g.setColor(ALERTA);
                g.drawRoundRect(origem.x + margem, origem.y + margem,
                        origem.width - 2 * margem, origem.height - 2 * margem, 14, 14);
            }
            case ESCUDO -> {
                double r = raio * 1.65;
                g.setColor(cor);
                g.draw(new java.awt.geom.Arc2D.Double(origem.getCenterX() - r, origem.getCenterY() - 2 - r,
                        2 * r, 2 * r, 90, -360 * p, java.awt.geom.Arc2D.OPEN));
            }
            case RENOVAR -> {
                int altura = 17;
                int largura = Math.min(86, origem.width - 17);
                g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int) (95 * (1 - p))));
                g.fillRoundRect(origem.x + 5, origem.y + origem.height - altura - 2, largura, altura, 8, 8);
                g.setColor(cor);
                g.drawRoundRect(origem.x + 5, origem.y + origem.height - altura - 2, largura, altura, 8, 8);
            }
            case TROCA, RECUO -> {
                Rectangle destino = limites(layer, tabuleiro, uso.destino());
                boolean troca = uso.carta() == Carta.TROCA;
                mover(g, atual.pecaOrigem(), origem, destino, raio, p, troca);
                if (troca) mover(g, atual.pecaDestino(), destino, origem, raio, p, true);
            }
            case JOGADA_DUPLA -> { }
        }
    }

    private static void mover(Graphics2D g, char marca, Rectangle origem, Rectangle destino, double raio,
                              double p, boolean cruzar) {
        double dx = destino.getCenterX() - origem.getCenterX();
        double dy = destino.getCenterY() - origem.getCenterY();
        double distancia = Math.hypot(dx, dy);
        double curva = cruzar && distancia > 0 ? Math.sin(Math.PI * p) * raio / distancia : 0;
        CasaJogo.desenharMarca(g, marca, origem.getCenterX() + p * dx - curva * dy,
                origem.getCenterY() - 2 + p * dy + curva * dx, raio, 1);
    }

    private static double suavizar(double progresso) {
        return progresso * progresso * (3 - 2 * progresso);
    }

    private static void destacar(Graphics2D g, JLayer<?> camada, JPanel tabuleiro, int posicao, Color cor) {
        if (posicao < 0 || posicao >= tabuleiro.getComponentCount()) return;
        Rectangle casa = limites(camada, tabuleiro, posicao);
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 50));
        g.fillRoundRect(casa.x + 3, casa.y + 3, casa.width - 6, casa.height - 6, 16, 16);
        g.setStroke(new BasicStroke(2.5f));
        g.setColor(cor);
        g.drawRoundRect(casa.x + 3, casa.y + 3, casa.width - 7, casa.height - 7, 16, 16);
    }

    private static Rectangle limites(JLayer<?> camada, JPanel tabuleiro, int posicao) {
        return SwingUtilities.convertRectangle(tabuleiro, tabuleiro.getComponent(posicao).getBounds(), camada);
    }

    private void desenharAviso(Graphics2D g, Rectangle visivel, Color cor, double escala) {
        String autor = Apresentacao.jogador(atual.uso().jogadorId());
        String acao = " usou " + ClienteJogoGUI.nomeCarta(atual.uso().carta());
        if (atual.uso().carta() == Carta.JOGADA_DUPLA && ultimoEstado.duplaAtiva()
                && ultimoEstado.turno() == atual.uso().jogadorId()) {
            acao += " · faltam " + ultimoEstado.colocacoesRestantes();
        }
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
