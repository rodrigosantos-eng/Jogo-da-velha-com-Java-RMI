package client;

import interfaces.Carta;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

import static client.EstiloJogo.*;

final class IntroducaoCartas extends JPanel {
    private static final long serialVersionUID = 1L;
    private final Carta[] cartas = Carta.values();
    private final JLabel disponibilidade = rotulo("", 13, Font.BOLD, X);
    private final JLabel titulo = rotulo("", 30, Font.BOLD, TEXTO);
    private final JLabel efeito = rotulo("", 14, Font.PLAIN, SECUNDARIO);
    private final JPanel ficha = new JPanel(new GridLayout(0, 1, 0, 5)) {
        private static final long serialVersionUID = 1L;
        @Override protected void paintChildren(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setComposite(AlphaComposite.SrcOver.derive(opacidade));
            g.translate(0, (int) ((1 - opacidade) * 14));
            super.paintChildren(g);
            g.dispose();
        }
    };
    private final Timer transicao = new Timer(16, e -> animar());
    private float opacidade = 1;
    private long inicio;
    private int indice;
    private transient List<Carta> oferta = List.of();

    IntroducaoCartas() {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        JLabel regra = rotulo("<html>Primeira carta após seu primeiro turno.<br>"
                + "Depois de usá-la, conclua mais um turno para liberar a segunda.</html>",
                13, Font.PLAIN, SECUNDARIO);
        add(regra, BorderLayout.NORTH);
        ficha.setBackground(SUPERFICIE);
        ficha.setBorder(new EmptyBorder(20, 16, 20, 16));
        ficha.add(disponibilidade);
        ficha.add(titulo);
        ficha.add(efeito);
        add(ficha, BorderLayout.CENTER);
        JPanel navegacao = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        navegacao.setOpaque(false);
        Botao anterior = new Botao("Anterior", false);
        Botao seguinte = new Botao("Próxima habilidade", true);
        seguinte.setName("proximaHabilidade");
        anterior.addActionListener(e -> exibir(Math.floorMod(indice - 1, cartas.length)));
        seguinte.addActionListener(e -> exibir((indice + 1) % cartas.length));
        navegacao.add(anterior);
        navegacao.add(seguinte);
        add(navegacao, BorderLayout.SOUTH);
    }

    void preparar(List<Carta> novaOferta) {
        oferta = novaOferta;
        exibir(oferta.isEmpty() ? 0 : oferta.getFirst().ordinal());
    }

    void mostrar(Carta carta) {
        exibir(carta.ordinal());
    }

    private void exibir(int posicao) {
        indice = posicao;
        Carta carta = cartas[indice];
        disponibilidade.setText((indice + 1) + "/" + cartas.length
                + (oferta.contains(carta) ? " · Na sua oferta" : " · Fora da sua oferta"));
        titulo.setText(ClienteJogoGUI.nomeCarta(carta));
        efeito.setText("<html>" + ClienteJogoGUI.efeitoCarta(carta) + "<br>"
                + ClienteJogoGUI.quandoUsar(carta) + "</html>");
        opacidade = 0.25f;
        inicio = System.nanoTime();
        transicao.restart();
        ficha.repaint();
    }

    void encerrar() {
        transicao.stop();
    }

    private void animar() {
        opacidade = Math.min(1, 0.25f + (System.nanoTime() - inicio) / 320_000_000f);
        ficha.repaint();
        if (opacidade == 1) encerrar();
    }

    @Override public void removeNotify() {
        encerrar();
        super.removeNotify();
    }
}
