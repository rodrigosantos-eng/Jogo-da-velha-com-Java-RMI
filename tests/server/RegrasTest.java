package server;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.EstadoJogo.Fase;
import interfaces.EstadoJogo.Resultado;
import interfaces.IJogo;
import interfaces.Sessao;

import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public final class RegrasTest {
    private static int verificacoes;

    public static void main(String[] args) throws Exception {
        selecaoEPrivacidade();
        fifoEVitoria();
        recargaDeCartas();
        sorteioEReordemDasPecas();
        removerEscudoEBloqueio();
        troca();
        dupla();
        relogio();
        abandono();
        limite();
        rmi();
        System.out.println("RegrasTest: " + verificacoes + " verificações aprovadas.");
    }

    private static void verificar(boolean condicao, String mensagem) {
        if (!condicao) throw new AssertionError(mensagem);
        verificacoes++;
    }

    private static final class Cenario {
        final Partida partida;
        final Sessao x;
        final Sessao o;
        final String primeiro;
        final String segundo;
        long agora;

        Cenario(long seed) {
            this(new Random(seed) {
                @Override public boolean nextBoolean() { return false; }
            });
        }

        Cenario(Random sorteio) {
            partida = new Partida(() -> agora, sorteio);
            x = partida.conectar("X", null);
            o = partida.conectar("O", null);
            primeiro = partida.obterEstado(x.token()).turno() == 1 ? x.token() : o.token();
            segundo = primeiro.equals(x.token()) ? o.token() : x.token();
        }

        EstadoJogo estado() {
            return partida.obterEstado(primeiro);
        }

        EstadoJogo outroEstado() {
            return partida.obterEstado(segundo);
        }

        void jogar(String token, int... casas) {
            for (int casa : casas) verificar(partida.realizarJogada(token, casa), "Colocação válida: " + casa);
        }

        void sequencia(int... casas) {
            for (int i = 0; i < casas.length; i++) jogar(i % 2 == 0 ? primeiro : segundo, casas[i]);
        }

        void usar(String token, Carta carta, int origem, int destino) {
            verificar(partida.usarCarta(token, carta, origem, destino), "Uso válido de " + carta);
        }
    }

    private static Cenario iniciar(List<Carta> primeiro, List<Carta> segundo) {
        Cenario c = cenarioComOfertas(primeiro, segundo);
        escolher(c.partida, c.primeiro, primeiro);
        escolher(c.partida, c.segundo, segundo);
        iniciarAposRevelacao(c);
        return c;
    }

    private static void iniciarAposRevelacao(Cenario c) {
        verificar(c.partida.confirmarLeitura(c.primeiro), "Primeiro jogador confirma a leitura");
        verificar(c.estado().fase() == Fase.ESCOLHA && c.estado().restanteMs() == 0,
                "Relógio aguarda a confirmação dos dois");
        verificar(c.partida.confirmarLeitura(c.segundo), "Segundo jogador confirma a leitura");
        verificar(c.estado().fase() == Fase.JOGANDO, "Partida começa depois da revelação");
        c.outroEstado();
    }

    // As escolhas determinísticas dos cenários consultam apenas a preparação interna do motor.
    @SuppressWarnings("unchecked")
    private static List<Carta> oferta(Partida partida, String token) {
        try {
            var jogadores = Partida.class.getDeclaredField("jogadores");
            jogadores.setAccessible(true);
            Object jogador = ((Object[]) jogadores.get(partida))[partida.obterEstado(token).jogadorId()];
            var oferta = jogador.getClass().getDeclaredField("oferta");
            oferta.setAccessible(true);
            return (List<Carta>) oferta.get(jogador);
        } catch (ReflectiveOperationException erro) {
            throw new AssertionError(erro);
        }
    }

    private static Cenario cenarioComOfertas(List<Carta> primeiro, List<Carta> segundo) {
        for (int seed = 0; seed < 100; seed++) {
            Cenario c = new Cenario(seed);
            if (oferta(c.partida, c.primeiro).containsAll(primeiro) && oferta(c.partida, c.segundo).containsAll(segundo)) return c;
        }
        throw new AssertionError("Nenhum sorteio compatível");
    }

    private static void escolher(Partida partida, String token, List<Carta> obrigatorias) {
        var cartas = new java.util.ArrayList<>(obrigatorias);
        for (Carta carta : oferta(partida, token)) {
            if (cartas.size() == 2) break;
            if (!cartas.contains(carta)) cartas.add(carta);
        }
        verificar(partida.escolherCartas(token, oferta(partida, token).indexOf(cartas.get(0)) + 1,
                oferta(partida, token).indexOf(cartas.get(1)) + 1), "Seleção válida");
    }

    private static void selecaoEPrivacidade() {
        Partida espera = new Partida(() -> 0, new Random(1));
        Sessao so = espera.conectar("X", null);
        verificar(espera.obterEstado(so.token()).fase() == Fase.ESPERA, "Espera por dois jogadores");
        verificar(!espera.realizarJogada(so.token(), 0), "Sem jogada com um jogador");
        Cenario c = cenarioComOfertas(List.of(), List.of());
        var oferta = oferta(c.partida, c.primeiro);
        verificar(new HashSet<>(oferta).size() == 4 && c.estado().fase() == Fase.ESCOLHA, "Oferta com quatro cartas distintas");
        verificar(c.estado().restanteMs() == 0, "Relógio parado durante a seleção");
        verificar(!c.partida.confirmarLeitura(c.primeiro), "Leitura exige mão confirmada");
        verificar(!c.partida.escolherCartas(c.primeiro, 1, 1), "Seleção duplicada recusada");
        verificar(!c.partida.escolherCartas(c.primeiro, 0, 1), "Posição zero recusada");
        verificar(!c.partida.escolherCartas(c.primeiro, 1, 5), "Posição fora da oferta recusada");
        verificar(c.estado().quantidadeCartasFechadas() == 4 && c.estado().mao().isEmpty(),
                "Antes da confirmação, o snapshot mostra apenas a quantidade");
        c.partida.conectar(null, c.primeiro);
        verificar(oferta.equals(oferta(c.partida, c.primeiro)), "Reconexão mantém as posições sorteadas");
        escolher(c.partida, c.primeiro, oferta.subList(0, 2));
        verificar(!c.partida.escolherCartas(c.primeiro, 3, 4), "Escolha confirmada não muda");
        var adversario = c.outroEstado();
        verificar(adversario.cartasAdversarias() == 2 && adversario.mao().isEmpty()
                && adversario.historico().isEmpty() && adversario.fase() == Fase.ESCOLHA, "Escolha privada e início simultâneo");
        try {
            c.partida.obterEstado("sessão inválida");
            throw new AssertionError("Consulta aceita sem token");
        } catch (SecurityException esperado) {
            verificacoes++;
        }
        try {
            c.partida.conectar("Terceiro", null);
            throw new AssertionError("Terceiro jogador aceito");
        } catch (IllegalStateException esperado) {
            verificacoes++;
        }
        var maoConfirmada = c.estado().mao();
        verificar(c.partida.conectar(null, c.primeiro).token().equals(c.primeiro), "Reconexão preserva token");
        verificar(c.estado().mao().equals(maoConfirmada) && c.estado().quantidadeCartasFechadas() == 0,
                "Reconexão preserva a ordem revelada e mantém os descartes ocultos");
        escolher(c.partida, c.segundo, List.of());
        verificar(c.estado().fase() == Fase.ESCOLHA && !c.partida.realizarJogada(c.primeiro, 0)
                && c.estado().restanteMs() == 0, "A revelação antecede a primeira jogada");
        iniciarAposRevelacao(c);
        verificar(c.estado().fase() == Fase.JOGANDO && c.estado().restanteMs() == 38_000, "Início com tempo mais reserva");
        Cenario outroSorteio = new Cenario(4096);
        verificar(c.estado().turno() != outroSorteio.estado().turno(), "Sorteio pode escolher X ou O para começar");
    }

    private static void fifoEVitoria() {
        var c = iniciar(List.of(Carta.REMOVER), List.of());
        c.sequencia(0, 1, 2, 3, 7, 8);
        verificar(!c.partida.realizarJogada(c.primeiro, 0), "Casa que envelheceria ainda está ocupada");
        verificar(!c.partida.realizarJogada(c.primeiro, 9), "Posição inválida recusada");
        verificar(!c.partida.realizarJogada(c.segundo, 6), "Jogada fora do turno recusada");
        c.jogar(c.primeiro, 4);
        var estado = c.estado();
        verificar(estado.tabuleiro()[0] == '-' && estado.idades()[2] == 1 && estado.idades()[7] == 2
                && estado.idades()[4] == 3 && estado.fase() == Fase.JOGANDO, "Quarta peça remove a mais antiga");
        c.jogar(c.segundo, 0);
        verificar(c.estado().idades()[0] == 3, "Adversário pode usar casa liberada no próprio turno");

        c = iniciar(List.of(), List.of());
        c.sequencia(0, 3, 1, 4, 7, 8, 2);
        verificar(c.estado().fase() == Fase.JOGANDO && c.estado().tabuleiro()[0] == '-', "FIFO precede verificação de linha");

        c = iniciar(List.of(), List.of());
        c.sequencia(0, 3, 1, 4, 2);
        int vencedor = c.estado().jogadorId();
        verificar(c.estado().resultado() == Resultado.LINHA && c.estado().vencedor() == vencedor, "Vitória com linha");
        verificar(!c.partida.realizarJogada(c.segundo, 8), "Partida terminada recusa ações");
        verificar(!c.partida.solicitarReinicio(c.primeiro) && c.estado().pediuRevanche(), "Primeira confirmação de revanche");
        verificar(c.partida.solicitarReinicio(c.segundo), "Segunda confirmação de revanche");
        estado = c.estado();
        verificar(estado.rodada() == 2 && estado.turno() == 3 - vencedor && estado.fase() == Fase.ESCOLHA
                && new String(estado.tabuleiro()).equals("---------") && estado.pedidosRevanche() == 0
                && estado.mao().isEmpty() && estado.quantidadeCartasFechadas() == 4 && estado.historico().isEmpty()
                && estado.reservasMs()[1] == 30_000 && estado.reservasMs()[2] == 30_000, "Revanche restaura estado; perdedor começa");
    }

    private static void recargaDeCartas() {
        var c = iniciar(List.of(Carta.BLOQUEIO, Carta.REMOVER), List.of());
        verificar(!c.partida.usarCarta(c.primeiro, Carta.BLOQUEIO, 8, -1), "Primeira carta começa em carga");
        c.jogar(c.primeiro, 0);
        verificar(c.estado().cartasLiberadas() && !c.outroEstado().cartasLiberadas(), "Carga individual após um turno");
        c.jogar(c.segundo, 1);
        verificar(!c.partida.usarCarta(c.primeiro, Carta.REMOVER, 1, -1), "Segunda carta respeita a ordem");
        c.usar(c.primeiro, Carta.BLOQUEIO, 8, -1);
        verificar(!c.estado().cartasLiberadas(), "Usar a primeira reinicia a carga");
        c.jogar(c.segundo, 2);
        verificar(!c.partida.usarCarta(c.primeiro, Carta.REMOVER, 1, -1), "Turno adversário não carrega a segunda");
        c.jogar(c.primeiro, 3);
        verificar(c.estado().cartasLiberadas(), "Um novo turno próprio carrega a segunda");
        c.jogar(c.segundo, 4);
        c.usar(c.primeiro, Carta.REMOVER, 1, -1);
        verificar(c.estado().mao().isEmpty() && !c.estado().cartasLiberadas(), "Mão vazia encerra o progresso");
    }

    private static void sorteioEReordemDasPecas() {
        for (boolean inverter : new boolean[]{false, true}) {
            var c = new Cenario(new Random(21) {
                @Override public boolean nextBoolean() { return inverter; }
            });
            var oferta = oferta(c.partida, c.primeiro);
            verificar(oferta.size() == 4 && oferta.stream().distinct().count() == 4, "Quatro cartas distintas");
            escolher(c.partida, c.primeiro, oferta.subList(0, 2));
            verificar(c.estado().mao().equals(inverter ? List.of(oferta.get(1), oferta.get(0)) : oferta.subList(0, 2)),
                    "Servidor revela a ordem sorteada já na seleção");
            verificar(c.outroEstado().mao().isEmpty(), "Ordem da mão continua privada");
        }

        var c = iniciar(List.of(Carta.RECUO, Carta.RENOVAR), List.of());
        c.sequencia(0, 1, 2, 3, 7, 8);
        verificar(!c.partida.usarCarta(c.primeiro, Carta.RECUO, 0, 1), "Recuo rejeita casa ocupada");
        verificar(!c.partida.usarCarta(c.primeiro, Carta.RECUO, 1, 5), "Recuo rejeita peça adversária");
        c.usar(c.primeiro, Carta.RECUO, 0, 4);
        var estado = c.estado();
        verificar(estado.tabuleiro()[0] == '-' && estado.idades()[4] == 1
                && estado.idades()[2] == 2 && estado.historico().getFirst().destino() == 4,
                "Recuo move e mantém fila, revela destino");
        c.jogar(c.segundo, 5);
        c.jogar(c.primeiro, 6);
        c.jogar(c.segundo, 1);
        verificar(!c.partida.usarCarta(c.primeiro, Carta.RENOVAR, 1, -1), "Renovar rejeita peça adversária");
        String tabuleiro = new String(c.estado().tabuleiro());
        c.usar(c.primeiro, Carta.RENOVAR, 2, -1);
        estado = c.estado();
        verificar(estado.idades()[7] == 1 && estado.idades()[6] == 2 && estado.idades()[2] == 3
                && tabuleiro.equals(new String(estado.tabuleiro())), "Renovar altera a fila e mantém as posições");

        c = iniciar(List.of(Carta.RECUO), List.of(Carta.BLOQUEIO));
        c.sequencia(0, 1, 2);
        c.usar(c.segundo, Carta.BLOQUEIO, 4, -1);
        verificar(!c.partida.usarCarta(c.primeiro, Carta.RECUO, 0, 4), "Recuo respeita Bloqueio");
    }

    private static void removerEscudoEBloqueio() {
        Cenario c = iniciar(List.of(Carta.ESCUDO, Carta.BLOQUEIO), List.of(Carta.REMOVER, Carta.TROCA));
        c.sequencia(0, 1, 2, 3, 7, 8);
        c.usar(c.primeiro, Carta.ESCUDO, 2, -1);
        verificar(c.estado().escudos()[2] == 3, "Escudo vale três próximos turnos");
        verificar(!c.partida.usarCarta(c.segundo, Carta.REMOVER, 2, -1), "Escudo impede Remover");
        verificar(!c.partida.usarCarta(c.segundo, Carta.TROCA, 1, 2), "Escudo impede Troca");
        verificar(c.outroEstado().mao().size() == 2 && c.estado().historico().size() == 1, "Tentativas inválidas preservam cartas");
        c.usar(c.segundo, Carta.REMOVER, 0, -1);
        verificar(c.estado().escudos()[2] == 2 && c.estado().idades()[2] == 1 && c.estado().tabuleiro()[0] == '-',
                "Remover atualiza a fila e carta conta como turno");
        c.jogar(c.primeiro, 0);
        verificar(c.estado().escudos()[2] == 1 && c.estado().idades()[7] == 2, "Repor peça removida não expulsa outra");
        verificar(!c.partida.usarCarta(c.segundo, Carta.REMOVER, 0, -1), "Carta gasta não pode ser reutilizada");
        c.jogar(c.segundo, 5);
        verificar(c.estado().escudos()[2] == 0, "Escudo expira no terceiro turno");
        c.usar(c.primeiro, Carta.BLOQUEIO, 4, -1);
        verificar(c.estado().bloqueios()[4] == c.outroEstado().jogadorId(), "Bloqueio marcado para o adversário");
        verificar(!c.partida.realizarJogada(c.segundo, 4), "Casa bloqueada");
        c.usar(c.segundo, Carta.TROCA, 3, 7);
        verificar(c.estado().bloqueios()[4] == 0 && c.estado().historico().size() == 4, "Bloqueio expira mesmo após carta");

        c = iniciar(List.of(Carta.ESCUDO, Carta.TROCA), List.of());
        c.sequencia(0, 1, 2, 3, 7, 8);
        c.usar(c.primeiro, Carta.ESCUDO, 0, -1);
        c.jogar(c.segundo, 6);
        verificar(!c.partida.usarCarta(c.primeiro, Carta.TROCA, 0, 3), "Troca rejeita peça própria protegida");
        c.jogar(c.primeiro, 4);
        verificar(c.estado().tabuleiro()[0] == '-' && c.estado().escudos()[0] == 0, "Escudo não evita FIFO");
    }

    private static void troca() {
        var c = iniciar(List.of(Carta.TROCA), List.of());
        c.sequencia(0, 1, 2, 3, 7, 8);
        int primeiro = c.estado().jogadorId();
        c.usar(c.primeiro, Carta.TROCA, 0, 3);
        var estado = c.estado();
        verificar(estado.idades()[3] == 1 && estado.idades()[0] == 2 && estado.tabuleiro()[3] == (primeiro == 1 ? 'X' : 'O'),
                "Troca conserva a idade de ambas as peças");

        c = iniciar(List.of(Carta.TROCA), List.of());
        c.sequencia(0, 1, 2, 3, 4, 6);
        c.usar(c.primeiro, Carta.TROCA, 0, 1);
        verificar(c.estado().vencedor() == c.outroEstado().jogadorId(), "Troca pode dar vitória ao adversário");

        c = iniciar(List.of(Carta.TROCA), List.of());
        c.sequencia(0, 1, 2, 3, 4, 6);
        c.usar(c.primeiro, Carta.TROCA, 0, 6);
        verificar(c.estado().vencedor() == c.estado().jogadorId(), "Troca pode dar vitória ao autor");

        c = iniciar(List.of(Carta.TROCA), List.of());
        c.sequencia(0, 1, 2, 3, 4, 5);
        c.usar(c.primeiro, Carta.TROCA, 4, 1);
        verificar(c.estado().resultado() == Resultado.EMPATE_LINHAS && c.estado().vencedor() == 0, "Duas linhas empatam");
        c.partida.solicitarReinicio(c.primeiro);
        c.partida.solicitarReinicio(c.segundo);
        verificar(c.estado().turno() == c.outroEstado().jogadorId(), "Após empate, alterna o primeiro jogador");
    }

    private static void dupla() {
        var c = iniciar(List.of(Carta.JOGADA_DUPLA, Carta.REMOVER), List.of());
        c.sequencia(0, 1, 2, 3, 6, 4);
        c.usar(c.primeiro, Carta.JOGADA_DUPLA, -1, -1);
        verificar(!c.partida.usarCarta(c.primeiro, Carta.REMOVER, 1, -1), "Dupla impede outra carta no início");
        c.jogar(c.primeiro, 8);
        var estado = c.estado();
        verificar(estado.duplaAtiva() && estado.colocacoesRestantes() == 1 && estado.tabuleiro()[0] == '-'
                && estado.turnos()[estado.jogadorId()] == 3, "Primeira colocação da dupla aplica FIFO e mantém turno");
        verificar(!c.partida.usarCarta(c.primeiro, Carta.REMOVER, 1, -1), "Dupla impede outra carta após a primeira colocação");
        c.jogar(c.primeiro, 7);
        verificar(c.estado().vencedor() == c.estado().jogadorId() && c.estado().tabuleiro()[2] == '-'
                && c.estado().turnos()[estado.jogadorId()] == 4, "Segunda colocação da dupla vence e conta um turno");

        c = iniciar(List.of(Carta.JOGADA_DUPLA), List.of());
        c.sequencia(0, 1, 2, 3, 6, 5);
        c.usar(c.primeiro, Carta.JOGADA_DUPLA, -1, -1);
        c.jogar(c.primeiro, 4);
        verificar(c.estado().fase() == Fase.ENCERRADA && c.estado().colocacoesRestantes() == 0, "Pode vencer na primeira colocação");

        c = iniciar(List.of(Carta.BLOQUEIO), List.of(Carta.JOGADA_DUPLA));
        c.sequencia(0, 1, 2, 3, 7, 8);
        c.usar(c.primeiro, Carta.BLOQUEIO, 4, -1);
        c.usar(c.segundo, Carta.JOGADA_DUPLA, -1, -1);
        verificar(!c.partida.realizarJogada(c.segundo, 4), "Bloqueio impede primeira colocação da dupla");
        c.jogar(c.segundo, 5);
        verificar(!c.partida.realizarJogada(c.segundo, 4), "Bloqueio impede segunda colocação da dupla");
        c.jogar(c.segundo, 6);
        verificar(c.estado().bloqueios()[4] == 0, "Bloqueio expira após a dupla completa");
    }

    private static void relogio() {
        var c = iniciar(List.of(Carta.ESCUDO), List.of());
        int id = c.estado().jogadorId();
        c.agora = 8_000;
        verificar(c.estado().reservasMs()[id] == 30_000, "Primeiros 8 s gratuitos");
        c.agora = 10_000;
        verificar(!c.partida.realizarJogada(c.primeiro, -1), "Ação inválida não reinicia o relógio");
        verificar(c.estado().reservasMs()[id] == 28_000 && c.estado().restanteMs() == 28_000, "Reserva corrente");
        c.sequencia(0, 1, 2, 3, 7, 8);
        verificar(c.estado().restanteMs() == 36_000, "Reserva persiste entre turnos");
        c.agora = 21_000;
        c.usar(c.primeiro, Carta.ESCUDO, 2, -1);
        verificar(c.estado().reservasMs()[id] == 25_000, "Uso de carta também gasta reserva");
        c.agora = 30_000;
        c.outroEstado();
        c.agora = 35_000;
        c.estado();
        c.agora = 59_000;
        verificar(!c.partida.realizarJogada(c.segundo, 6), "Ação no prazo é substituída pela jogada automática");
        verificar(c.estado().reservasMs()[3 - id] == 0 && c.estado().turnos()[3 - id] == 4,
                "Timeout usa toda a reserva e conta o turno");

        c = iniciar(List.of(), List.of());
        c.agora = 38_000;
        var aposTimeout = c.estado();
        verificar(aposTimeout.turnos()[aposTimeout.jogadorId()] == 1, "Timeout contabiliza uma colocação na abertura");
        c.jogar(c.segundo, new String(aposTimeout.tabuleiro()).indexOf('-'));
        verificar(c.estado().restanteMs() == 8_000, "Sem reserva restam somente os 8 s gratuitos");

        c = iniciar(List.of(Carta.JOGADA_DUPLA), List.of());
        c.sequencia(0, 1, 2, 3, 6, 4);
        c.agora = 10_000;
        c.usar(c.primeiro, Carta.JOGADA_DUPLA, -1, -1);
        verificar(c.estado().restanteMs() == 28_000, "Ativar Jogada dupla não reinicia o relógio");
        c.jogar(c.primeiro, 8);
        c.agora = 38_000;
        estadoAposDupla(c);
    }

    private static void estadoAposDupla(Cenario c) {
        var estado = c.estado();
        char marca = estado.jogadorId() == 1 ? 'X' : 'O';
        verificar(estado.tabuleiro()[2] == '-' && estado.tabuleiro()[8] == marca
                && new String(estado.tabuleiro()).chars().filter(peca -> peca == marca).count() == 3
                && estado.turnos()[estado.jogadorId()] == 4
                && estado.reservasMs()[estado.jogadorId()] == 0 && !estado.duplaAtiva(),
                "Timeout da dupla completa somente a colocação pendente");
    }

    private static void abandono() {
        var c = iniciar(List.of(), List.of());
        c.agora = 20_000;
        c.outroEstado();
        c.agora = 38_000;
        c.partida.atualizar();
        c.agora = 44_999;
        c.outroEstado();
        c.agora = 45_000;
        var sessao = c.partida.conectar(null, c.primeiro);
        var estado = c.estado();
        verificar(estado.turnos()[sessao.jogadorId()] == 1, "Relógio continua até o abandono");
        verificar(estado.resultado() == Resultado.ABANDONO && estado.vencedor() == 3 - sessao.jogadorId(),
                "Reconectar no prazo vencido não desfaz abandono");

        c = iniciar(List.of(), List.of());
        c.jogar(c.primeiro, 4);
        var estadoAntes = c.estado();
        c.agora = 20_000;
        c.outroEstado();
        c.agora = 44_999;
        var reconectado = c.partida.conectar(null, c.primeiro);
        c.outroEstado();
        c.agora = 45_000;
        var depois = c.estado();
        verificar(depois.fase() == Fase.JOGANDO && reconectado.jogadorId() == estadoAntes.jogadorId()
                && depois.tabuleiro()[4] == estadoAntes.tabuleiro()[4]
                && depois.rodada() == estadoAntes.rodada() && depois.restanteMs() < estadoAntes.restanteMs(),
                "Reconexão antes do limite preserva o jogo sem restaurar o relógio");

        c = cenarioComOfertas(List.of(), List.of());
        c.agora = 45_000;
        c.partida.atualizar();
        verificar(c.estado().resultado() == Resultado.ABANDONO_MUTUO, "Seleção também detecta abandono mútuo");
    }

    private static void limite() {
        var c = iniciar(List.of(), List.of());
        int[] jogadas = {0, 2, 1, 3, 7, 5, 8, 6};
        for (int i = 0; i < 60; i++) {
            String token = i % 2 == 0 ? c.primeiro : c.segundo;
            c.jogar(token, jogadas[i % jogadas.length]);
        }
        var estado = c.estado();
        verificar(estado.resultado() == Resultado.LIMITE_TURNOS && estado.turnos()[1] == 30
                && estado.turnos()[2] == 30, "Empate após 30 turnos de cada jogador");
    }

    private static void rmi() throws Exception {
        var tempo = new AtomicLong();
        var ticks = new CountDownLatch(2);
        var registry = LocateRegistry.createRegistry(1099);
        try (var servente = new JogoServant(0, () -> {
            long instante = tempo.get();
            if (instante > 0 && Thread.currentThread().getName().equals("relogio-partida")) ticks.countDown();
            return instante;
        }, new Random(2))) {
            registry.rebind("JogoService", servente);
            var remoto = (IJogo) LocateRegistry.getRegistry("127.0.0.1", 1099).lookup("JogoService");
            var x = remoto.conectar("X", null);
            var o = remoto.conectar("O", null);
            for (var sessao : List.of(x, o)) {
                verificar(remoto.obterEstado(sessao.token()).quantidadeCartasFechadas() == 4, "Oferta fechada via RMI");
                verificar(remoto.escolherCartas(sessao.token(), 1, 2), "Seleção via RMI");
            }
            verificar(remoto.confirmarLeitura(x.token()), "Leitura do primeiro via RMI");
            verificar(remoto.obterEstado(o.token()).fase() == Fase.ESCOLHA, "Aguardando segunda leitura via RMI");
            verificar(remoto.confirmarLeitura(o.token()), "Leitura do segundo via RMI");
            var primeiro = remoto.obterEstado(x.token()).turno() == 1 ? x : o;
            var pool = Executors.newFixedThreadPool(2);
            try {
                var inicio = new CountDownLatch(1);
                var a = pool.submit(() -> {
                    inicio.await();
                    return remoto.realizarJogada(primeiro.token(), 0);
                });
                var b = pool.submit(() -> {
                    inicio.await();
                    return remoto.realizarJogada(primeiro.token(), 1);
                });
                inicio.countDown();
                verificar(a.get(3, TimeUnit.SECONDS) ^ b.get(3, TimeUnit.SECONDS), "Duas jogadas concorrentes aceitam somente uma");
            } finally {
                pool.shutdownNow();
            }
            var snapshot = remoto.obterEstado(primeiro.token());
            verificar(snapshot.turnos()[primeiro.jogadorId()] == 1, "Concorrência conta somente um turno");
            Arrays.fill(snapshot.tabuleiro(), '-');
            snapshot.reservasMs()[primeiro.jogadorId()] = -1;
            var outroSnapshot = remoto.obterEstado(primeiro.token());
            verificar(!new String(outroSnapshot.tabuleiro()).equals("---------")
                    && outroSnapshot.reservasMs()[primeiro.jogadorId()] == 30_000, "Snapshots RMI são independentes");
            tempo.set(38_000);
            verificar(ticks.await(3, TimeUnit.SECONDS), "Scheduler avança sem consultas");
            verificar(remoto.obterEstado(primeiro.token()).turnos()[3 - primeiro.jogadorId()] == 1, "Timeout via scheduler");
        } finally {
            UnicastRemoteObject.unexportObject(registry, true);
        }
    }
}
