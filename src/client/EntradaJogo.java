package client;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Arrays;
import java.util.function.Consumer;

import static client.EstiloJogo.*;

final class EntradaJogo extends JPanel {
    private static final long serialVersionUID = 1L;

    record Dados(String servidor, String nome, String token) {}

    private final JTextField servidor = new JTextField(22);
    private final JTextField nome = new JTextField(22);
    private final JPasswordField token = new JPasswordField(22);
    private final JLabel aviso = rotulo(" ", 13, Font.PLAIN, SECUNDARIO);
    private final Botao modoEntrar = new Botao("Entrar", false);
    final Botao modoReconectar = new Botao("Reconectar", false);
    final Botao enviar = new Botao("Entrar", true);
    private final JPanel credencial = new JPanel(new CardLayout());
    private final transient Consumer<Dados> conectar;
    private boolean reconexao;
    private boolean ocupada;

    EntradaJogo(String host, String tokenInicial, Consumer<Dados> conectar) {
        super(new BorderLayout());
        this.conectar = conectar;
        servidor.setText(host);
        servidor.setName("servidor");
        nome.setName("nome");
        token.setName("tokenReconexao");
        if (tokenInicial != null) token.setText(tokenInicial);
        setBackground(FUNDO);

        JPanel conteudo = coluna();
        conteudo.setBorder(new EmptyBorder(22, 22, 22, 22));
        conteudo.add(rotulo("Jogo da Velha", 29, Font.BOLD, TEXTO));
        conteudo.add(Box.createVerticalStrut(12));

        JPanel painel = painel(16);
        JPanel formulario = coluna();
        JPanel modos = new JPanel(new GridLayout(1, 2, 8, 0));
        modos.setOpaque(false);
        modos.add(modoEntrar);
        modos.add(modoReconectar);
        formulario.add(modos);
        formulario.add(Box.createVerticalStrut(12));
        formulario.add(campo("Servidor · endereço ou nome", servidor));
        formulario.add(Box.createVerticalStrut(8));
        credencial.setOpaque(false);
        credencial.add(campo("Seu nome", nome), "nome");
        credencial.add(campo("Token privado", token), "token");
        formulario.add(credencial);
        formulario.add(Box.createVerticalStrut(8));
        formulario.add(aviso);
        formulario.add(Box.createVerticalStrut(7));
        formulario.add(enviar);
        painel.add(formulario);
        conteudo.add(painel);
        JScrollPane rolagem = new JScrollPane(conteudo, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        rolagem.setBorder(null);
        rolagem.getViewport().setBackground(FUNDO);
        rolagem.getVerticalScrollBar().setUnitIncrement(20);
        add(rolagem);

        modoEntrar.addActionListener(e -> modo(false));
        modoReconectar.addActionListener(e -> modo(true));
        enviar.addActionListener(e -> enviar());
        for (JTextField campo : new JTextField[]{servidor, nome, token}) campo.addActionListener(e -> enviar());
        modo(tokenInicial != null);
    }

    private static JPanel campo(String texto, JTextField entrada) {
        JPanel campo = coluna();
        JLabel legenda = rotulo(texto, 12, Font.BOLD, TEXTO);
        legenda.setLabelFor(entrada);
        campo.add(legenda);
        entrada.setBackground(SUPERFICIE);
        entrada.setForeground(TEXTO);
        entrada.setCaretColor(X);
        entrada.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDA),
                new EmptyBorder(7, 8, 7, 8)));
        entrada.setMaximumSize(new Dimension(Integer.MAX_VALUE, entrada.getPreferredSize().height));
        campo.add(entrada);
        return campo;
    }

    private void modo(boolean reconexao) {
        this.reconexao = reconexao;
        modoEntrar.setSelected(!reconexao);
        modoReconectar.setSelected(reconexao);
        ((CardLayout) credencial.getLayout()).show(credencial, reconexao ? "token" : "nome");
        enviar.setText(reconexao ? "Reconectar" : "Entrar");
        aviso.setText(" ");
    }

    void enviar() {
        if (ocupada) return;
        String host = servidor.getText().strip();
        if (host.isEmpty() || host.chars().anyMatch(Character::isWhitespace) || host.contains("://")) {
            erro("Informe um endereço de servidor válido.", servidor);
            return;
        }
        char[] senha = token.getPassword();
        String credencial = reconexao ? new String(senha).strip() : nome.getText().strip();
        Arrays.fill(senha, '\0');
        if (credencial.isEmpty()) {
            erro(reconexao ? "Informe o token privado." : "Informe seu nome.", reconexao ? token : nome);
            return;
        }
        definirOcupada(true);
        aviso.setForeground(X);
        aviso.setText("Conectando…");
        enviar.setText("Conectando…");
        conectar.accept(new Dados(host, reconexao ? null : credencial, reconexao ? credencial : null));
    }

    void falhou(String mensagem) {
        definirOcupada(false);
        aviso.setForeground(ALERTA);
        aviso.setText(mensagem);
        enviar.setText("Tentar novamente");
    }

    void concluir() {
        token.setText("");
    }

    private void erro(String mensagem, JTextField campo) {
        aviso.setForeground(ALERTA);
        aviso.setText(mensagem);
        campo.requestFocusInWindow();
    }

    private void definirOcupada(boolean ocupada) {
        this.ocupada = ocupada;
        enviar.setEnabled(!ocupada);
        modoEntrar.setEnabled(!ocupada);
        modoReconectar.setEnabled(!ocupada);
        servidor.setEditable(!ocupada);
        nome.setEditable(!ocupada);
        token.setEditable(!ocupada);
    }
}
