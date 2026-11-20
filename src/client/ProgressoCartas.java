package client;

import interfaces.EstadoJogo;

import javax.swing.*;
import java.awt.*;

import static client.EstiloJogo.*;

final class ProgressoCartas extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int ETAPAS = 1;
    private static final long DURACAO_NS = 280_000_000;
    private final Botao[] botoes = {new Botao("", false), new Botao("", false)};
    private final JProgressBar[] barras = {barra(X), barra(O)};
    private final int[] destinos = new int[2];
    private final int[] origens = new int[2];
    private final Timer animacao = new Timer(16, e -> animar());
    private int rodada = -1;
    private boolean liberadas;
    private long inicio;

    ProgressoCartas() {
        super(new GridLayout(1, 2, 8, 0));
        setOpaque(false);
        for (int i = 0; i < botoes.length; i++) {
            int jogador = i;
            JPanel coluna = coluna();
            botoes[i].setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            botoes[i].addActionListener(e -> explicar(jogador));
            coluna.add(botoes[i]);
            coluna.add(Box.createVerticalStrut(3));
            coluna.add(barras[i]);
            add(coluna);
        }
        setVisible(false);
    }

    private static JProgressBar barra(Color cor) {
        JProgressBar barra = new JProgressBar(0, 100);
        barra.setForeground(cor);
        barra.setBackground(SUPERFICIE);
        barra.setBorderPainted(false);
        barra.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
        barra.setPreferredSize(new Dimension(100, 6));
        return barra;
    }

    void mostrar(EstadoJogo estado) {
        boolean jogando = estado.fase() == EstadoJogo.Fase.JOGANDO;
        setVisible(jogando);
        if (!jogando) {
            animacao.stop();
            rodada = -1;
            return;
        }
        boolean nova = rodada != estado.rodada();
        boolean mudou = false;
        for (int i = 0; i < botoes.length; i++) {
            int carga = estado.jogadores().get(i).cargaCarta();
            int etapas = Math.max(0, carga);
            String marca = Apresentacao.jogador(i + 1);
            botoes[i].setText(marca + (carga < 0 ? " · Sem cartas" : " · " + etapas + "/" + ETAPAS));
            botoes[i].setToolTipText(descricao(i, carga));
            botoes[i].setEnabled(carga >= 0);
            botoes[i].setSelected(carga == 1);
            barras[i].getAccessibleContext().setAccessibleName("Abertura de " + marca);
            if (destinos[i] != etapas * 100) {
                destinos[i] = etapas * 100;
                mudou = true;
            }
            if (nova) barras[i].setValue(destinos[i]);
        }
        rodada = estado.rodada();
        if (nova) animacao.stop();
        boolean liberou = estado.cartasLiberadas() && !liberadas;
        liberadas = estado.cartasLiberadas();
        if (!nova && (mudou || liberou)) {
            for (int i = 0; i < barras.length; i++) origens[i] = barras[i].getValue();
            inicio = System.nanoTime();
            animacao.restart();
        }
    }

    private void animar() {
        double progresso = Math.min(1, (System.nanoTime() - inicio) / (double) DURACAO_NS);
        double suavizado = 1 - Math.pow(1 - progresso, 3);
        for (int i = 0; i < barras.length; i++) {
            barras[i].setValue((int) Math.round(origens[i] + (destinos[i] - origens[i]) * suavizado));
        }
        if (progresso == 1) animacao.stop();
    }

    private String descricao(int jogador, int etapas) {
        String marca = Apresentacao.jogador(jogador + 1);
        return switch (etapas) {
            case 1 -> marca + " tem uma carta pronta para usar na sua vez.";
            case 0 -> "Falta um turno completo de " + marca + ".";
            default -> marca + " usou todas as cartas.";
        };
    }

    private void explicar(int jogador) {
        JPopupMenu menu = new JPopupMenu();
        JLabel texto = rotulo("<html>" + descricao(jogador, destinos[jogador] / 100)
                + "<br>Após usar a primeira carta, conclua mais um turno para liberar a segunda.</html>", 12, Font.PLAIN, TEXTO);
        texto.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        menu.setBackground(PAINEL);
        menu.add(texto);
        menu.show(botoes[jogador], 0, botoes[jogador].getHeight());
    }

    @Override public void removeNotify() {
        animacao.stop();
        super.removeNotify();
    }
}
