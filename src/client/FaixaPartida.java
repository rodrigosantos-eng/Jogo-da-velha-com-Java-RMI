package client;

import interfaces.EstadoJogo;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

import static client.EstiloJogo.*;

/** Faixa fixa, alimentada pelo tempo do servidor. */
final class FaixaPartida extends JPanel {
    private static final long serialVersionUID = 1L;
    private final JLabel turno = rotulo("", 17, Font.BOLD, TEXTO);
    private final JLabel alerta = rotulo("Tempo acabando", 12, Font.BOLD, ALERTA);
    private final JLabel acao = rotulo("", 13, Font.PLAIN, SECUNDARIO);
    private String avisoTurno = "";

    FaixaPartida() {
        super(new BorderLayout(10, 4));
        setBackground(PAINEL);
        setBorder(new EmptyBorder(9, 16, 9, 16));
        add(turno, BorderLayout.CENTER);
        add(alerta, BorderLayout.EAST);
        add(acao, BorderLayout.SOUTH);
        setVisible(false);
    }

    void mostrar(EstadoJogo estado, boolean conectado, String instrucao) {
        boolean jogando = estado != null && estado.fase() == EstadoJogo.Fase.JOGANDO;
        setVisible(jogando);
        if (!jogando) return;

        boolean local = estado.turno() == estado.jogadorId();
        boolean urgente = conectado && estado.restanteMs() <= 3_000;
        String vez = local ? "Sua vez" : "Vez de " + Apresentacao.jogador(estado.turno());
        turno.setText(conectado ? vez + " · " + Apresentacao.segundos(estado.restanteMs()) + " s" : "Conexão perdida");
        turno.setForeground(urgente ? ALERTA : conectado && local ? X : TEXTO);
        alerta.setVisible(urgente);
        acao.setText(instrucao);
        acao.setToolTipText(instrucao);

        String turnoId = estado.rodada() + "/" + (estado.turnos()[1] + estado.turnos()[2]);
        if (urgente && !turnoId.equals(avisoTurno)) {
            avisoTurno = turnoId;
            Toolkit.getDefaultToolkit().beep();
        }
    }
}
