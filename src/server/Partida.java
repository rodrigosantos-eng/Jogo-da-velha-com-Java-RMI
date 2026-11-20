package server;

import interfaces.Carta;
import interfaces.EstadoJogo;
import interfaces.EstadoJogo.Fase;
import interfaces.EstadoJogo.Resultado;
import interfaces.EstadoJogo.UsoCarta;
import interfaces.Sessao;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.random.RandomGenerator;

/** Motor da partida. O servente serializa todos os acessos. */
final class Partida {
    static final long TEMPO_LIVRE_MS = 8_000;
    static final long RESERVA_MS = 30_000;
    static final long ABANDONO_MS = 45_000;
    private static final int LIMITE_TURNOS = 30;
    private static final int DURACAO_ESCUDO = 3;
    private static final int[][] LINHAS = {
        {0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6},
        {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}
    };

    private static final class Jogador {
        final Sessao sessao;
        final String nome;
        final List<Peca> fila = new ArrayList<>(3);
        List<Carta> oferta = List.of();
        final List<Carta> mao = new ArrayList<>(2);
        long contato;
        long reserva;
        int colocacoes;
        int turnos;
        int liberarCartaNoTurno;
        boolean escolheu;
        boolean revanche;

        Jogador(int id, String nome) {
            this.nome = nome.strip();
            sessao = new Sessao(id, UUID.randomUUID().toString());
        }

        void preparar(long agora, List<Carta> novasCartas) {
            contato = agora;
            reserva = RESERVA_MS;
            colocacoes = 0;
            turnos = 0;
            liberarCartaNoTurno = 1;
            escolheu = false;
            revanche = false;
            oferta = novasCartas;
            mao.clear();
            fila.clear();
        }
    }

    private static final class Peca {
        final int dono;
        int casa;
        int escudo;

        Peca(int dono, int casa) {
            this.dono = dono;
            this.casa = casa;
        }
    }

    private final LongSupplier relogio;
    private final RandomGenerator sorteio;
    private final Jogador[] jogadores = new Jogador[3];
    private final Peca[] tabuleiro = new Peca[9];
    private final int[] bloqueios = new int[9];
    private final List<UsoCarta> historico = new ArrayList<>();
    private Fase fase = Fase.ESPERA;
    private Resultado resultado = Resultado.SEM_RESULTADO;
    private int totalJogadores;
    private int rodada;
    private int inicial;
    private int turno;
    private int vencedor;
    private int colocacoesRestantes;
    private boolean duplaAtiva;
    static final long REVELACAO_MS = 1_500;
    private long inicioAposRevelacao = Long.MAX_VALUE;
    private long inicioTurno;

    Partida(LongSupplier relogio, RandomGenerator sorteio) {
        this.relogio = relogio;
        this.sorteio = sorteio;
    }

    Sessao conectar(String nome, String token) {
        if (token != null && !token.isBlank()) return contato(token).sessao;
        long agora = atualizar();
        if (nome == null || nome.isBlank()) throw new IllegalArgumentException("Informe o nome.");
        if (totalJogadores == 2) throw new IllegalStateException("A partida já tem dois jogadores.");
        Jogador jogador = new Jogador(++totalJogadores, nome);
        jogadores[totalJogadores] = jogador;
        jogador.contato = agora;
        if (totalJogadores == 2) preparar(agora, sorteio.nextInt(2) + 1);
        return jogador.sessao;
    }

    private void preparar(long agora, int primeiro) {
        Arrays.fill(tabuleiro, null);
        Arrays.fill(bloqueios, 0);
        historico.clear();
        rodada++;
        inicial = primeiro;
        turno = primeiro;
        vencedor = 0;
        colocacoesRestantes = 0;
        resultado = Resultado.SEM_RESULTADO;
        fase = Fase.ESCOLHA;
        inicioAposRevelacao = Long.MAX_VALUE;
        duplaAtiva = false;
        for (int id = 1; id <= 2; id++) {
            List<Carta> baralho = new ArrayList<>(List.of(Carta.values()));
            for (int i = baralho.size() - 1; i > 0; i--) {
                Collections.swap(baralho, i, sorteio.nextInt(i + 1));
            }
            jogadores[id].preparar(agora, List.copyOf(baralho.subList(0, 4)));
        }
    }

    private Jogador autenticar(String token) {
        for (int id = 1; id <= totalJogadores; id++) {
            if (jogadores[id].sessao.token().equals(token)) return jogadores[id];
        }
        throw new SecurityException("Sessão inválida.");
    }

    private Jogador contato(String token) {
        Jogador jogador = autenticar(token);
        jogador.contato = atualizar();
        return jogador;
    }

    boolean escolherCartas(String token, int primeira, int segunda) {
        Jogador jogador = contato(token);
        if (fase != Fase.ESCOLHA || jogador.escolheu || primeira == segunda
                || primeira < 1 || primeira > jogador.oferta.size()
                || segunda < 1 || segunda > jogador.oferta.size()) return false;
        jogador.mao.add(jogador.oferta.get(primeira - 1));
        jogador.mao.add(jogador.oferta.get(segunda - 1));
        if (sorteio.nextBoolean()) Collections.swap(jogador.mao, 0, 1);
        jogador.escolheu = true;
        if (jogadores[outro(jogador.sessao.jogadorId())].escolheu) {
            inicioAposRevelacao = jogador.contato + REVELACAO_MS;
        }
        return true;
    }

    boolean realizarJogada(String token, int casa) {
        Jogador jogador = contato(token);
        if (!podeAgir(jogador) || !casaLivre(casa)) return false;
        colocar(casa, jogador.contato);
        return true;
    }

    boolean usarCarta(String token, Carta carta, int origem, int destino) {
        Jogador jogador = contato(token);
        if (!podeAgir(jogador) || duplaAtiva || !cartaLiberada(jogador)
                || carta == null || jogador.mao.getFirst() != carta || !alvosValidos(carta, origem, destino)) {
            return false;
        }

        jogador.mao.removeFirst();
        // O turno que usa a carta termina antes de começar a recarga.
        jogador.liberarCartaNoTurno = jogador.turnos + 2;
        int alvo = carta == Carta.JOGADA_DUPLA ? -1 : origem;
        historico.add(new UsoCarta(turno, carta, alvo, carta == Carta.TROCA || carta == Carta.RECUO ? destino : -1));
        switch (carta) {
            case REMOVER -> remover(tabuleiro[origem]);
            case BLOQUEIO -> bloqueios[origem] = outro(turno);
            case ESCUDO -> {
                // O encerramento do turno de uso também decrementa o contador.
                tabuleiro[origem].escudo = DURACAO_ESCUDO + 1;
            }
            case TROCA -> trocar(origem, destino);
            case RECUO -> {
                Peca peca = tabuleiro[origem];
                tabuleiro[origem] = null;
                peca.casa = destino;
                tabuleiro[destino] = peca;
            }
            case RENOVAR -> {
                Peca peca = tabuleiro[origem];
                jogador.fila.remove(peca);
                jogador.fila.add(peca);
            }
            case JOGADA_DUPLA -> {
                duplaAtiva = true;
                colocacoesRestantes = 2;
                return true;
            }
        }
        concluirTurno(jogador.contato);
        return true;
    }

    private boolean alvosValidos(Carta carta, int origem, int destino) {
        return switch (carta) {
            case REMOVER -> pertence(origem, outro(turno)) && tabuleiro[origem].escudo == 0;
            case BLOQUEIO -> casaValida(origem) && tabuleiro[origem] == null && bloqueios[origem] == 0;
            case ESCUDO, RENOVAR -> pertence(origem, turno);
            case RECUO -> pertence(origem, turno) && casaLivre(destino);
            case TROCA -> pertence(origem, turno) && pertence(destino, outro(turno))
                    && tabuleiro[origem].escudo == 0 && tabuleiro[destino].escudo == 0;
            case JOGADA_DUPLA -> true;
        };
    }

    private void trocar(int origem, int destino) {
        Peca propria = tabuleiro[origem];
        Peca adversaria = tabuleiro[destino];
        propria.casa = destino;
        adversaria.casa = origem;
        tabuleiro[destino] = propria;
        tabuleiro[origem] = adversaria;
    }

    private void colocar(int casa, long instante) {
        Jogador jogador = jogadores[turno];
        Peca peca = new Peca(turno, casa);
        tabuleiro[casa] = peca;
        jogador.fila.add(peca);
        jogador.colocacoes++;
        if (jogador.fila.size() > 3) remover(jogador.fila.get(0));
        colocacoesRestantes--;
        if (colocacoesRestantes == 0 || encontrarLinha(turno) != null) concluirTurno(instante);
    }

    private void remover(Peca peca) {
        tabuleiro[peca.casa] = null;
        jogadores[peca.dono].fila.remove(peca);
    }

    private void concluirTurno(long instante) {
        Jogador jogador = jogadores[turno];
        jogador.reserva = Math.max(0, jogador.reserva - Math.max(0, instante - inicioTurno - TEMPO_LIVRE_MS));
        jogador.turnos++;
        for (int i = 0; i < tabuleiro.length; i++) {
            if (bloqueios[i] == turno) bloqueios[i] = 0;
            if (tabuleiro[i] != null && tabuleiro[i].escudo > 0) tabuleiro[i].escudo--;
        }
        boolean x = encontrarLinha(1) != null;
        boolean o = encontrarLinha(2) != null;
        if (x && o) encerrar(Resultado.EMPATE_LINHAS, 0);
        else if (x || o) encerrar(Resultado.LINHA, x ? 1 : 2);
        else if (jogadores[1].turnos >= LIMITE_TURNOS && jogadores[2].turnos >= LIMITE_TURNOS) {
            encerrar(Resultado.LIMITE_TURNOS, 0);
        } else {
            turno = outro(turno);
            iniciarTurno(instante);
        }
    }

    private void iniciarTurno(long instante) {
        inicioTurno = instante;
        duplaAtiva = false;
        colocacoesRestantes = 1;
    }

    private void encerrar(Resultado motivo, int ganhador) {
        fase = Fase.ENCERRADA;
        resultado = motivo;
        vencedor = ganhador;
        colocacoesRestantes = 0;
    }

    long atualizar() {
        long agora = relogio.getAsLong();
        while (fase == Fase.JOGANDO || fase == Fase.ESCOLHA) {
            long prazoX = jogadores[1].contato + ABANDONO_MS;
            long prazoO = jogadores[2].contato + ABANDONO_MS;
            long abandono = Math.min(prazoX, prazoO);
            long jogada = fase == Fase.JOGANDO ? prazoTurno() : Long.MAX_VALUE;
            if (fase == Fase.ESCOLHA && agora >= inicioAposRevelacao && inicioAposRevelacao < abandono) {
                fase = Fase.JOGANDO;
                iniciarTurno(inicioAposRevelacao);
                continue;
            }
            if (agora < Math.min(abandono, jogada)) break;
            if (abandono <= jogada) {
                if (fase == Fase.JOGANDO) {
                    Jogador ativo = jogadores[turno];
                    ativo.reserva = reservaAtual(abandono);
                }
                if (prazoX == prazoO) encerrar(Resultado.ABANDONO_MUTUO, 0);
                else encerrar(Resultado.ABANDONO, prazoX < prazoO ? 2 : 1);
            } else {
                int anterior = turno;
                do {
                    List<Integer> livres = new ArrayList<>(9);
                    for (int i = 0; i < tabuleiro.length; i++) {
                        if (casaLivre(i)) livres.add(i);
                    }
                    colocar(livres.get(sorteio.nextInt(livres.size())), jogada);
                } while (fase == Fase.JOGANDO && turno == anterior);
            }
        }
        return agora;
    }

    private long prazoTurno() {
        return inicioTurno + TEMPO_LIVRE_MS + jogadores[turno].reserva;
    }

    private long reservaAtual(long instante) {
        return Math.max(0, prazoTurno() - Math.max(instante, inicioTurno + TEMPO_LIVRE_MS));
    }

    boolean solicitarReinicio(String token) {
        Jogador jogador = contato(token);
        if (fase != Fase.ENCERRADA) return false;
        jogador.revanche = true;
        if (!jogadores[outro(jogador.sessao.jogadorId())].revanche) return false;
        preparar(jogador.contato, outro(vencedor == 0 ? inicial : vencedor));
        return true;
    }

    EstadoJogo obterEstado(String token) {
        Jogador jogador = contato(token);
        int id = jogador.sessao.jogadorId();
        Jogador adversario = jogadores[outro(id)];
        char[] marcas = new char[9];
        int[] idades = new int[9];
        int[] escudos = new int[9];
        int[] turnos = new int[3];
        long[] reservas = new long[3];
        var perfis = new ArrayList<EstadoJogo.PerfilJogador>(2);
        Arrays.fill(marcas, '-');
        for (int dono = 1; dono <= totalJogadores; dono++) {
            Jogador atual = jogadores[dono];
            perfis.add(new EstadoJogo.PerfilJogador(atual.nome, atual.colocacoes, atual.fila.size(), atual.escolheu, cargaCarta(atual)));
            turnos[dono] = atual.turnos;
            reservas[dono] = fase == Fase.JOGANDO && turno == dono
                    ? reservaAtual(jogador.contato) : atual.reserva;
            for (int i = 0; i < atual.fila.size(); i++) {
                Peca peca = atual.fila.get(i);
                marcas[peca.casa] = dono == 1 ? 'X' : 'O';
                idades[peca.casa] = i + 1;
                escudos[peca.casa] = peca.escudo;
            }
        }
        boolean pediuAdversario = adversario != null && adversario.revanche;
        int pedidos = (jogador.revanche ? 1 : 0) + (pediuAdversario ? 1 : 0);
        int[] linha = resultado == Resultado.LINHA ? encontrarLinha(vencedor).clone() : new int[0];
        return new EstadoJogo(fase, resultado, id, totalJogadores, turno, vencedor, rodada,
                colocacoesRestantes, marcas, idades, escudos, bloqueios.clone(), linha, turnos, reservas,
                fase == Fase.JOGANDO ? prazoTurno() - jogador.contato : 0,
                cartaLiberada(jogador), fase == Fase.JOGANDO && duplaAtiva, jogador.escolheu, jogador.revanche, pedidos,
                fase == Fase.ESCOLHA && !jogador.escolheu ? jogador.oferta.size() : 0,
                List.copyOf(jogador.mao),
                adversario == null ? 0 : adversario.mao.size(), List.copyOf(historico), List.copyOf(perfis));
    }

    private boolean cartaLiberada(Jogador jogador) {
        return fase == Fase.JOGANDO && cargaCarta(jogador) == 1;
    }

    private int cargaCarta(Jogador jogador) {
        if (jogador.mao.isEmpty()) return -1;
        return jogador.turnos >= jogador.liberarCartaNoTurno ? 1 : 0;
    }

    private boolean podeAgir(Jogador jogador) {
        return fase == Fase.JOGANDO && jogador.sessao.jogadorId() == turno;
    }

    private int[] encontrarLinha(int dono) {
        for (int[] linha : LINHAS) {
            if (pertence(linha[0], dono) && pertence(linha[1], dono) && pertence(linha[2], dono)) return linha;
        }
        return null;
    }

    private boolean pertence(int casa, int dono) {
        return casaValida(casa) && tabuleiro[casa] != null && tabuleiro[casa].dono == dono;
    }

    private boolean casaLivre(int casa) {
        return casaValida(casa) && tabuleiro[casa] == null && bloqueios[casa] != turno;
    }

    private boolean casaValida(int casa) {
        return casa >= 0 && casa < tabuleiro.length;
    }

    private int outro(int jogador) {
        return 3 - jogador;
    }
}
