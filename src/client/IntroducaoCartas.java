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
    private final JLabel titulo = rotulo("", 26, Font.BOLD, TEXTO);
    private final JLabel efeito = rotulo("", 14, Font.PLAIN, SECUNDARIO);
    private final JPanel ficha = new JPanel(new BorderLayout(12, 0));
    private final Botao seguinte = new Botao("Próxima habilidade", true);
    private final DemonstracaoCarta demo = new DemonstracaoCarta();
    private final Timer transicao = new Timer(16, e -> animar());
    private long inicio;
    private int indice;
    private transient List<Carta> oferta = List.of();

    IntroducaoCartas() {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        JPanel regras = coluna();
        regras.add(rotulo("Guia das habilidades", 16, Font.BOLD, TEXTO));
        regras.add(rotulo("<html><b>1ª carta:</b> conclua um turno seu.<br>"
                + "<b>2ª carta:</b> use a primeira e conclua mais um turno seu.</html>",
                13, Font.PLAIN, SECUNDARIO));
        add(regras, BorderLayout.NORTH);
        ficha.setBackground(SUPERFICIE);
        ficha.setBorder(new EmptyBorder(8, 12, 8, 12));
        JPanel identidade = coluna();
        identidade.add(disponibilidade);
        identidade.add(titulo);
        identidade.add(Box.createVerticalStrut(5));
        identidade.add(efeito);
        ficha.add(identidade, BorderLayout.CENTER);
        demo.setPreferredSize(new Dimension(128, 128));
        ficha.add(demo, BorderLayout.WEST);
        add(ficha, BorderLayout.CENTER);
        JPanel navegacao = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        navegacao.setOpaque(false);
        Botao anterior = new Botao("Anterior", false);
        seguinte.setName("proximaHabilidade");
        anterior.addActionListener(e -> exibir(Math.floorMod(indice - 1, cartas.length)));
        seguinte.addActionListener(e -> exibir((indice + 1) % cartas.length));
        Botao repetir = new Botao("Rever efeito", false);
        repetir.setName("reverEfeito");
        repetir.addActionListener(e -> exibir(indice));
        navegacao.add(anterior);
        navegacao.add(repetir);
        navegacao.add(seguinte);
        add(navegacao, BorderLayout.SOUTH);
    }

    void compactar(boolean compacto) {
        demo.setPreferredSize(new Dimension(compacto ? 92 : 128, 128));
        seguinte.setText(compacto ? "Próxima" : "Próxima habilidade");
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
        titulo.setForeground(DemonstracaoCarta.cor(carta));
        titulo.setText(ClienteJogoGUI.nomeCarta(carta));
        efeito.setText("<html><div style='width: 160px'>" + ClienteJogoGUI.efeitoCarta(carta) + "<br>"
                + dicaRapida(carta) + "</div></html>");
        demo.mostrar(carta, 0);
        inicio = System.nanoTime();
        transicao.restart();

    }

    private static String dicaRapida(Carta carta) {
        return switch (carta) {
            case REMOVER -> "Desmonte uma ameaça.";
            case BLOQUEIO -> "Feche uma ameaça.";
            case ESCUDO -> "Proteja sua melhor peça.";
            case RECUO -> "Mantenha a idade da peça.";
            case RENOVAR -> "A posição fica igual.";
            case TROCA -> "Confira as duas linhas.";
            case JOGADA_DUPLA -> "Tente completar uma linha.";
        };
    }

    void encerrar() {
        transicao.stop();
    }

    private void animar() {
        float progresso = Math.min(1, (System.nanoTime() - inicio) / 1_100_000_000f);
        demo.mostrar(cartas[indice], progresso);
        if (progresso == 1) encerrar();
    }

    @Override public void removeNotify() {
        encerrar();
        super.removeNotify();
    }
}
