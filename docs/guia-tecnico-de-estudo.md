# Guia técnico de estudo do Jogo da Velha Multiplayer

Comece pelo caminho de uma jogada. Abra `ClienteJogoGUI.java` no método `agirNaCasa`, siga a chamada `realizarJogada` pelo contrato RMI e termine em `Partida.colocar`. Depois volte pelo caminho da consulta `obterEstado` para ver como os dois clientes recebem o novo tabuleiro.

## 1. Arquitetura

O jogo tem três processos em uma partida típica. Um executa o servidor, e os outros dois executam clientes Swing ou terminal. O servidor mantém uma única partida em memória. Os clientes enviam ações, como colocar uma peça ou usar uma carta, e apresentam cópias do estado recebido.

```mermaid
flowchart LR
    X["Cliente X · Swing ou terminal"] -->|"chamadas IJogo"| J["JogoServant · TCP 1100"]
    O["Cliente O · Swing ou terminal"] -->|"chamadas IJogo"| J
    X -. "lookup JogoService" .-> R["RMI Registry · TCP 1099"]
    O -. "lookup JogoService" .-> R
    R -. "stub para o cliente" .-> J
    J -->|"operações sincronizadas"| P["Partida · regras e estado em memória"]
    A["Atualização periódica · 100 ms"] --> J
```

| Pasta ou classe | Responsabilidade |
|---|---|
| `src/interfaces` | Contrato `IJogo` e dados compartilhados `EstadoJogo`, `Sessao` e `Carta`. |
| `ServidorJogo` | Cria o Registry e publica o serviço `JogoService`. |
| `JogoServant` | Exporta o objeto remoto, coordena o acesso concorrente e agenda a atualização de prazos. |
| `Partida` | Valida ações, administra tabuleiro, cartas e turnos e produz snapshots por jogador. |
| `src/client` | Interface Swing, cliente de terminal e apresentação compartilhada. |
| `tests` | Testes executáveis do motor, da integração RMI e da interface Swing. |

Fontes principais em [ServidorJogo.java](../src/server/ServidorJogo.java), [JogoServant.java](../src/server/JogoServant.java) e [Partida.java](../src/server/Partida.java).

## 2. Tecnologias utilizadas

| Tecnologia | Uso no projeto |
|---|---|
| Java 21 | Linguagem e JDK usados na compilação. O projeto usa recursos como `record`, enumerações e expressões `switch`. |
| Java RMI e JRMP | Chamadas remotas entre os processos Java. O Registry fornece o stub pelo nome `JogoService`. |
| Swing e AWT | Janelas, componentes, eventos de teclado e mouse, layouts e desenho do tabuleiro. |
| `SwingWorker` | Executa chamadas RMI em segundo plano e aplica o resultado na thread de eventos do Swing. |
| `javax.swing.Timer` | Solicita atualizações da GUI e avança animações. |
| `ScheduledExecutorService` | Atualiza prazos no servidor mesmo sem entrada dos jogadores. |
| `System.nanoTime()` | Mede o tempo transcorrido no servidor, convertido para milissegundos. |
| `javac` e `java` | Compilam e executam fontes, servidor, clientes e testes diretamente pelo JDK. |

## 3. Comunicação RMI e dados

O ponto de entrada `ServidorJogo.main` cria o Registry na porta 1099. O construtor padrão de `JogoServant` exporta o objeto na porta 1100. O cliente usa a primeira porta para localizar a referência. As chamadas de jogo usam o stub obtido no Registry.

Em `ClienteJogoGUI.conectar`, o cliente usa o serviço para obter sua sessão.

```java
jogo = (IJogo) LocateRegistry.getRegistry(entradaPartida.servidor(), 1099).lookup("JogoService");
return jogo.conectar(entradaPartida.nome(), entradaPartida.token());
```

`IJogo` define sete operações. `conectar` cria ou recupera uma sessão. `obterEstado` consulta o snapshot. `escolherCartas` e `confirmarLeitura` conduzem a preparação. `realizarJogada` e `usarCarta` executam ações. `solicitarReinicio` registra um pedido de revanche.

- **Sessão** — `Sessao` contém o identificador do jogador e seu token privado. O token autentica as ações e recupera a mesma sessão em uma reconexão.
- **Snapshot** — `EstadoJogo` é um objeto serializável com fase, tabuleiro, turno, relógio, efeitos, histórico e outros dados de apresentação. As casas usam índices de **0 a 8**. Os vetores de jogadores usam os índices **1 e 2**.
- **Privacidade** — antes da escolha, o snapshot informa quantas cartas fechadas existem. Depois, inclui apenas a mão confirmada do solicitante. O uso de uma carta aparece no histórico público.
- **Retornos** — métodos de ação costumam devolver `true` quando aceitos e `false` quando a regra recusa a ação. Em `solicitarReinicio`, `false` também pode indicar que o primeiro pedido foi registrado. O cliente consulta o snapshot para distinguir os casos.

Leitura complementar em [IJogo.java](../src/interfaces/IJogo.java), [EstadoJogo.java](../src/interfaces/EstadoJogo.java) e [relatório técnico RMI](relatorio-tecnico-rmi.md).

## 4. Front-end Swing e cliente de terminal

### Interface gráfica

`EntradaJogo` apresenta os formulários de entrada e reconexão. `ClienteJogoGUI` coordena a sessão, a rede e os componentes da interface. `TelaSorteio` apresenta as cartas fechadas e a revelação. `IntroducaoCartas` abre o guia das habilidades. `CasaJogo` desenha e recebe a interação com cada posição. `FaixaPartida` exibe turno, tempo e próxima ação.

As chamadas remotas passam por `ClienteJogoGUI.remoto`. O método cria um `SwingWorker` para chamar o serviço em segundo plano. Quando a chamada termina, `done()` recebe o resultado na thread de eventos. O código verifica se a janela foi fechada, descarta consultas iniciadas antes de uma ação mais recente e trata falhas de comunicação.

`consultar` usa essa infraestrutura para buscar e aplicar o snapshot.

```java
private void consultar() {
    if (sessao != null) remoto(() -> jogo.obterEstado(sessao.token()), this::mostrar, true);
}
```

O polling solicita `obterEstado` a cada 250 ms quando a janela pode consultar. `mostrar` recebe o snapshot, atualiza a fase visível e entrega o histórico a `AvisoHabilidade`. A prévia de uma colocação usa o tabuleiro e as idades do snapshot. Ela ajuda a prever o resultado visual da ação, cuja validação ocorre em `Partida`.

`AvisoHabilidade` desenha a notificação sobre o tabuleiro usando `JLayer`. `EfeitoHabilidade` compara os snapshots para decidir se há dados suficientes para animar um movimento de peça. Quando falta um estado intermediário, o cliente destaca as casas conhecidas. O aviso usa a rodada e o avanço no histórico para evitar repetições.

### Cliente de terminal

`ClienteJogo` resolve o mesmo stub de `IJogo`, lê comandos com `Scanner` e consulta a partida periodicamente enquanto aguarda entrada. Use `e 1 3` para selecionar dois versos, `p` para confirmar a leitura e `j 4` para colocar na casa 4. A lógica de jogo continua no mesmo servidor.

Veja [ClienteJogoGUI.java](../src/client/ClienteJogoGUI.java), [TelaSorteio.java](../src/client/TelaSorteio.java), [AvisoHabilidade.java](../src/client/AvisoHabilidade.java) e [ClienteJogo.java](../src/client/ClienteJogo.java).

## 5. Back-end e regras

### Validação e fila de idade

Em `Partida`, o tabuleiro é um vetor de nove posições. Cada jogador tem uma fila de suas peças, da mais antiga para a mais recente. Uma peça tem dono, posição e duração de escudo. A mesma peça é referenciada pelo tabuleiro e pela fila.

```java
boolean realizarJogada(String token, int casa) {
    Jogador jogador = contato(token);
    if (!podeAgir(jogador) || !casaLivre(casa)) return false;
    colocar(casa, jogador.contato);
    return true;
}
```

`contato` autentica a sessão, processa prazos vencidos e atualiza o registro de contato. `podeAgir` verifica a fase e o turno. `casaLivre` verifica limites, ocupação e bloqueio. Dentro de `colocar`, o seguinte trecho aplica a política de idade antes de verificar a linha.

```java
jogador.fila.add(peca);
jogador.colocacoes++;
if (jogador.fila.size() > 3) remover(jogador.fila.get(0));
colocacoesRestantes--;
if (colocacoesRestantes == 0 || encontrarLinha(turno) != null) concluirTurno(instante);
```

`Remover` retira a peça do tabuleiro e da fila. `Troca` e `Recuo` mudam posições preservando a fila. `Renovar` move a peça para o final da fila e mantém sua posição. `Jogada dupla` abre duas colocações no mesmo turno. O motor verifica vitória após cada colocação.

### Concorrência, relógio e abandono

As chamadas de X, O e do agendador podem chegar em threads diferentes. Os métodos remotos de `JogoServant` e sua atualização periódica usam o mesmo monitor. Cada operação valida e altera o estado enquanto detém esse monitor.

```java
@Override public synchronized boolean realizarJogada(String token, int posicao) {
    return partida.realizarJogada(token, posicao);
}
```

`Partida.atualizar` compara o prazo de jogada com os prazos de abandono. O turno tem 8 segundos iniciais e pode consumir a reserva individual de 30 segundos. Quando o prazo expira, o servidor escolhe uma casa válida. Se houver uma dupla em andamento, completa as colocações pendentes enquanto a partida continuar. Sem contato autenticado por 45 segundos, o servidor processa abandono. Reconectar no mesmo servidor recupera a sessão e o estado corrente.

## 6. Fluxo completo da aplicação

1. **Abrir a sala.** O servidor publica `JogoService`, os clientes localizam o stub e cada jogador recebe seu token.
2. **Escolher e ler as cartas.** Com dois jogadores, o servidor passa de `ESPERA` para `ESCOLHA`. Cada jogador escolhe duas posições fechadas e recebe sua ordem privada. O primeiro turno começa após as duas chamadas aceitas de `confirmarLeitura`.
3. **Fazer uma jogada.** O clique em `CasaJogo` chama `agirNaCasa`. O cliente faz a verificação visual, envia `realizarJogada` ou `usarCarta` e solicita uma nova consulta.
4. **Aplicar a regra.** `JogoServant` encaminha a ação a `Partida`. A colocação atualiza tabuleiro e fila. O uso de carta também entra no histórico público e altera a recarga da mão. Uma jogada comum aparece no tabuleiro do próximo snapshot.
5. **Atualizar as telas.** Cada cliente consulta seu próprio `EstadoJogo`, atualiza a faixa de turno, as casas, as cartas e o histórico. O adversário percebe a ação quando seu polling recebe o novo estado.
6. **Encerrar e pedir revanche.** Em `ENCERRADA`, os clientes exibem o resultado. Depois de dois pedidos, o servidor prepara nova rodada na fase `ESCOLHA`, preservando as sessões.

## 7. Como executar e depurar

Na raiz, compile com JDK 21 e um shell Bash.

```bash
javac -encoding UTF-8 -d build src/interfaces/*.java src/server/*.java src/client/*.java tests/server/*.java tests/client/*.java
```

Abra três terminais na raiz. Execute `java -cp build server.ServidorJogo` no primeiro e `java -cp build client.ClienteJogoGUI` nos outros dois. Para acompanhar pelo texto, use `java -cp build client.ClienteJogo` em um dos terminais de jogador. Os comandos de PowerShell e de LAN estão no [README](../README.md).

Se colocar um ponto de interrupção no servidor em uma partida manual, a pausa altera o tempo observado ao retomar a execução. Para estudar prazos, prefira `RegrasTest`, que injeta um relógio controlado. Ao depurar uma jogada comum, inspecione `turno`, `tabuleiro`, a fila do jogador e `colocacoesRestantes` em `Partida.colocar`. Depois compare com os campos do snapshot em `ClienteJogoGUI.mostrar`.

## 8. Testes e roteiro de estudo

Execute os testes com as portas 1099 e 1100 livres.

```bash
java -cp build server.RegrasTest
java -cp build client.GuiTest
```

`RegrasTest` exercita regras e integração RMI com relógio injetado. `GuiTest` usa duas janelas Swing e um serviço RMI real para percorrer entrada, jogadas, uso de carta, resultado, revanche e reconexão. Execute o teste gráfico em uma sessão gráfica ou com `xvfb-run -a java -cp build client.GuiTest`.

Siga estes três caminhos no código.

1. **Uma colocação comum** — em `agirNaCasa → realizarJogada → colocar`, localize onde o servidor verifica se a casa é válida e onde atualiza a fila.
2. **A quarta peça** — pergunte em qual ponto a peça antiga sai e por que a vitória só pode ser calculada depois.
3. **Uma carta e sua recarga** — siga `usarCarta → historico → obterEstado → AvisoHabilidade`. Compare o instante em que o turno atual termina com o momento em que a segunda carta fica pronta.

Veja os testes em [RegrasTest.java](../tests/server/RegrasTest.java) e [GuiTest.java](../tests/client/GuiTest.java). Consulte também as [regras completas](jogo-da-velha-multiplayer-regras.md) e o [roteiro de validação](implementacao-e-testes.md).
