# Relatório técnico — Interfaces remotas e consistência do jogo

Este relatório descreve a implementação atual do jogo da velha multiplayer em Java RMI. O contrato remoto está em `src/interfaces/IJogo.java`; sua implementação é `src/server/JogoServant.java`, que delega as regras e o estado para `src/server/Partida.java`.

## 3. Especificação das Interfaces Remotas

### 3.1. Contrato e comunicação

A interface `IJogo` estende `java.rmi.Remote` e declara os sete métodos remotamente invocáveis da aplicação. Todos declaram `java.rmi.RemoteException`, conforme o contrato RMI:

```java
public interface IJogo extends Remote {
    Sessao conectar(String nome, String tokenReconexao)
            throws RemoteException;

    EstadoJogo obterEstado(String token)
            throws RemoteException;

    boolean escolherCartas(String token, int primeira, int segunda)
            throws RemoteException;

    boolean confirmarLeitura(String token) throws RemoteException;

    boolean realizarJogada(String token, int posicao)
            throws RemoteException;

    boolean usarCarta(String token, Carta carta, int origem, int destino)
            throws RemoteException;

    boolean solicitarReinicio(String token)
            throws RemoteException;
}
```

O servidor registra o serviço como `JogoService` no RMI Registry, na porta TCP 1099. O cliente consulta o Registry para obter o stub; depois, as invocações são direcionadas ao objeto `JogoServant`, exportado na porta TCP 1100 na configuração padrão. O stub e a infraestrutura RMI transportam os parâmetros, resultados e exceções entre os processos.

O método `close()`, disponibilizado por `AutoCloseable` no servente, é uma operação local de encerramento dos recursos. Ele não pertence à interface `IJogo` e não integra o contrato remoto.

### 3.2. Tipos utilizados

| Tipo | Conteúdo e finalidade |
|---|---|
| `String` | Transporta nome e token de sessão. O token privado identifica o jogador nas operações autenticadas. |
| `int` | Representa posições do tabuleiro, de 0 a 8, e os alvos das cartas. |
| `boolean` | Indica aceitação da ação, com a particularidade do retorno de revanche descrita adiante. |
| `Carta` | Enumeração com `REMOVER`, `BLOQUEIO`, `ESCUDO`, `TROCA` e `JOGADA_DUPLA`. |
| `Sessao` | Objeto serializável contendo `jogadorId` e `token`, retornado no ingresso ou na reconexão. |
| `EstadoJogo` | Objeto serializável com uma cópia do estado público e dos dados privados do jogador solicitante. |

`Sessao` e `EstadoJogo` implementam `Serializable` e declaram `serialVersionUID = 1L`. São transportados por valor: o cliente recebe dados serializados, sem referências diretas às estruturas internas do servidor. A enumeração `Carta` também pode ser transportada pela serialização Java.

O objeto `EstadoJogo` contém fase, resultado, jogador solicitante, quantidade de jogadores registrados, turno, vencedor, rodada, colocações restantes, tabuleiro, idades das peças, escudos, bloqueios, linha vencedora, contadores de turnos, reservas e tempo restante. Também informa seleção de cartas, pedidos de revanche, quantidade de cartas fechadas e mão confirmada do solicitante, quantidade de cartas adversárias e histórico público. Os vetores por jogador usam os índices 1 e 2; as casas do tabuleiro usam os índices 0 a 8. O valor `vencedor == 0` deve ser interpretado em conjunto com a fase: durante a partida não há vencedor definido; em uma partida encerrada representa empate.

### 3.3. Listagem detalhada dos métodos

#### 3.3.1. `conectar`

**Assinatura:** `Sessao conectar(String nome, String tokenReconexao) throws RemoteException`.

- **Parâmetros:** `nome` é obrigatório no novo ingresso; `tokenReconexao` contém a credencial de uma sessão existente. Um token nulo ou vazio solicita um novo ingresso.
- **Retorno:** `Sessao` com o identificador atribuído e o token privado. Na reconexão, conserva o identificador e o token anteriores; o nome informado é ignorado na reconexão.
- **Exceções:** `RemoteException` para falhas da invocação remota; `IllegalArgumentException` para nome nulo ou em branco no novo ingresso; `IllegalStateException` quando um novo ingresso é solicitado com as duas vagas ocupadas; `SecurityException` quando o token de reconexão não corresponde a uma sessão.
- **Comportamento:** processa prazos pendentes e registra ou reconecta o participante. A segunda inscrição leva à seleção de cartas. Uma reconexão não desfaz um resultado de abandono já consolidado.

#### 3.3.2. `obterEstado`

**Assinatura:** `EstadoJogo obterEstado(String token) throws RemoteException`.

- **Parâmetro:** `token`, credencial do jogador solicitante.
- **Retorno:** `EstadoJogo`, construído como uma cópia independente e filtrado para o solicitante. Nenhuma oferta é transmitida. A resposta inclui a quantidade de cartas fechadas antes da seleção ou a mão confirmada do solicitante depois dela, além do estado público.
- **Exceções:** `RemoteException` para falhas remotas; `SecurityException` para sessão inválida, inclusive token nulo.
- **Comportamento:** atualiza os prazos, registra o contato autenticado e produz o snapshot. Portanto, consultar o estado também participa do heartbeat usado na detecção de abandono.

#### 3.3.3. `escolherCartas`

**Assinatura:** `boolean escolherCartas(String token, int primeira, int segunda) throws RemoteException`.

- **Parâmetros:** `token` autentica o participante; `primeira` e `segunda` identificam duas posições distintas de 1 a 4.
- **Retorno:** `true` se a seleção for aceita; `false` se a fase não permitir a escolha, o jogador já tiver confirmado, as posições forem iguais ou estiverem fora de 1 a 4.
- **Exceções:** `RemoteException` e `SecurityException`, nas condições gerais de comunicação e autenticação.
- **Comportamento:** armazena a escolha privada após sortear a ordem das duas cartas. Cada escolha confirmada fica disponível apenas ao jogador que a fez. `confirmarLeitura(token)` registra que esse jogador já leu sua mão. Quando os dois confirmam a leitura, o servidor inicia a fase `JOGANDO` e o relógio. A leitura confirmada é preservada na reconexão.

#### 3.3.4. `confirmarLeitura`

**Assinatura:** `boolean confirmarLeitura(String token) throws RemoteException`.

- **Parâmetro** — O token autentica o jogador que leu a mão.
- **Retorno** — `true` registra a leitura de uma mão confirmada durante `ESCOLHA`. Fora dessa fase ou antes da confirmação da mão, retorna `false`.
- **Comportamento** — Quando o segundo jogador confirma a leitura, o servidor inicia o primeiro turno e seu relógio. A reconexão recupera o estado de leitura.

#### 3.3.5. `realizarJogada`

**Assinatura:** `boolean realizarJogada(String token, int posicao) throws RemoteException`.

- **Parâmetros:** `token` identifica o jogador; `posicao` informa uma casa de 0 a 8.
- **Retorno:** `true` para colocação aceita; `false` se a partida não estiver em andamento, não for a vez do jogador, a posição estiver fora dos limites, a casa estiver ocupada ou estiver bloqueada para ele.
- **Exceções:** `RemoteException` e `SecurityException`.
- **Comportamento:** coloca a peça, remove a mais antiga caso a fila ultrapasse três peças e verifica vitória. Finaliza o turno quando não houver outra colocação pendente da Jogada dupla.

#### 3.3.6. `usarCarta`

**Assinatura:** `boolean usarCarta(String token, Carta carta, int origem, int destino) throws RemoteException`.

- **Parâmetros:** `token` autentica o usuário; `carta` identifica o poder; `origem` e `destino` indicam os alvos conforme a tabela abaixo.
- **Retorno:** `true` quando o efeito é aplicado; `false` para carta nula, indisponível ou já utilizada, fase ou turno incompatível, carta fora da ordem da mão ou ainda em recarga, segunda carta no mesmo turno ou alvos inválidos/protegidos.
- **Exceções:** `RemoteException` e `SecurityException`.
- **Comportamento:** valida os alvos antes de aplicar o efeito e consumir a carta. Registra o uso no histórico público e verifica o resultado. Todas as cartas finalizam o turno, exceto Jogada dupla, que habilita duas colocações no turno atual.

| Carta | `origem` | `destino` |
|---|---|---|
| `REMOVER` | Casa com peça adversária sem escudo | Ignorado |
| `BLOQUEIO` | Casa vazia, ainda sem bloqueio | Ignorado |
| `ESCUDO` | Casa com peça própria | Ignorado |
| `TROCA` | Casa com peça própria sem escudo | Casa com peça adversária sem escudo |
| `RECUO` | Casa com peça própria | Casa vazia e não bloqueada |
| `RENOVAR` | Casa com peça própria | Ignorado |
| `JOGADA_DUPLA` | Ignorado; clientes enviam `-1` | Ignorado; clientes enviam `-1` |

#### 3.3.7. `solicitarReinicio`

**Assinatura:** `boolean solicitarReinicio(String token) throws RemoteException`.

- **Parâmetro:** `token` identifica quem solicita a revanche.
- **Retorno:** `true` somente quando os dois pedidos estão registrados e o reinício é efetivado. `false` pode significar que o pedido foi registrado e aguarda o adversário, ou que a fase/quantidade de jogadores não permite reiniciar. O cliente consulta `pediuRevanche` e `pedidosRevanche` para distinguir essas situações.
- **Exceções:** `RemoteException` e `SecurityException`.
- **Comportamento:** registra o pedido sem apagar o primeiro pedido recebido. Quando ambos aceitam, reinicializa os dados da rodada e retorna à seleção de cartas, preservando as sessões.

### 3.4. Tratamento de falhas

As recusas esperadas das regras são representadas predominantemente por `false`. As exceções de autenticação e de ingresso são não verificadas e não aparecem na cláusula `throws`, mas podem ser propagadas ao chamador remoto. A implementação concreta pode omitir `throws RemoteException`; a declaração permanece obrigatória para quem usa o contrato `IJogo`.

Os clientes tratam falhas em blocos genéricos de captura. No terminal, uma falha de comando ou invocação é informada ao usuário; o polling informa perda de comunicação e continua tentando. Na GUI, as chamadas são executadas por `SwingWorker`. Falhas de ingresso são exibidas na janela. Se uma sessão já foi aberta, o cliente indica a perda da conexão e continua o polling. Não há uma classe própria de exceção para cada regra de negócio.

## 4. Tratamento de Concorrência e Estado do Jogo

### 4.1. Estado centralizado e fases da partida

O backend mantém uma única instância de `Partida` associada ao objeto remoto. Ela contém o tabuleiro, as filas de peças, ofertas e mãos, reservas, registros de contato, pedidos de revanche, efeitos temporários, histórico e resultado. O cliente envia intenções; a validação e a alteração do estado oficial acontecem no servidor.

As fases organizam as operações permitidas:

| Fase | Operações e transições principais |
|---|---|
| `ESPERA` | Aguarda o segundo participante; não aceita jogadas. |
| `ESCOLHA` | Recebe as seleções privadas, disponibiliza a mão de cada jogador e aguarda as duas confirmações de leitura. Também verifica abandono. |
| `JOGANDO` | Aceita ações do jogador da vez e processa expirações, vitória, empate e abandono. |
| `ENCERRADA` | Recusa novas jogadas; permite consulta e negociação de revanche. |

### 4.2. Exclusão mútua no objeto remoto

O runtime RMI pode atender requisições de clientes em threads diferentes. Para impedir que essas threads alterem simultaneamente a partida, todos os sete métodos públicos que implementam `IJogo` em `JogoServant` são declarados `synchronized`.

Cada chamada adquire o monitor da mesma instância de `JogoServant`. Enquanto uma thread executa uma operação, as demais aguardam a liberação desse monitor. Isso abrange tanto alterações quanto consultas, impedindo que um snapshot seja construído durante uma modificação parcial. A liberação e a aquisição do monitor também garantem a visibilidade das alterações entre as threads.

A classe `Partida` não declara seus próprios métodos como `synchronized`. A garantia de concorrência decorre do acesso através do servente; um novo caminho de acesso ao motor deve respeitar o mesmo monitor ou fornecer sincronização equivalente.

### 4.3. Validação e alteração na mesma seção crítica

Uma jogada realiza autenticação, processamento de prazos, validação de fase/turno/casa, colocação, atualização da fila, remoção por idade, verificação de vitória e eventual passagem de turno dentro da chamada protegida pelo monitor. Outra requisição não consegue observar o tabuleiro entre a colocação e a remoção da peça antiga.

Por exemplo, se duas requisições do mesmo jogador tentarem jogar em casas diferentes no mesmo turno comum, a primeira que adquirir o monitor poderá ser aceita. Ela altera o turno antes de liberar o monitor. A segunda, ao executar, revalida o turno atualizado e é recusada. Não há garantia de que a ordem de aquisição do monitor corresponda à ordem de envio pela rede.

Na Jogada dupla, duas colocações são intencionalmente permitidas. Sua ativação e cada colocação são chamadas distintas, protegidas individualmente. Entre elas, o estado preserva o jogador da vez e a quantidade de colocações restantes. O adversário pode consultar o estado intermediário, mas não pode colocar peças fora de seu turno. A flag da dupla impede outra carta no mesmo turno.

O mesmo princípio protege a seleção simultânea e a revanche: as chamadas são processadas em sequência, mantendo as decisões de ambos sem perder atualizações. O reinício só ocorre quando os dois pedidos estão presentes.

### 4.4. Sincronização do relógio com as requisições

O `ScheduledExecutorService` possui uma única thread de atualização, denominada `relogio-partida`. O servente agenda `partida.atualizar()` a cada 100 ms. Essa tarefa entra em `synchronized (this)` usando o mesmo objeto que protege os métodos remotos. Assim, timeout, abandono e ações dos clientes não modificam o estado simultaneamente.

O período de 100 ms representa a frequência programada, não uma garantia de execução em tempo real. Se uma chamada estiver com o monitor, a tarefa espera. Ao executar, o motor compara o instante atual com os prazos e processa os eventos vencidos em ordem temporal, considerando o prazo da jogada e o de abandono.

O relógio padrão usa `System.nanoTime()` convertido para milissegundos, apropriado para medir intervalos sem depender de ajustes no relógio civil. Uma requisição autenticada chama a atualização de prazos antes de validar sua ação. Portanto, uma ação recebida após o prazo é avaliada contra o estado resultante do timeout; ela não recupera o turno expirado.

As consultas periódicas dos clientes atualizam o último contato autenticado. A ausência de contato por 45 segundos produz abandono. O scheduler mantém esse controle mesmo sem novas requisições. Uma ação recusada não consome a carta nem aplica a colocação solicitada, mas ainda pode atualizar o contato e processar eventos de tempo que já estavam vencidos.

### 4.5. Preservação dos invariantes e isolamento das respostas

As rotinas do motor mantêm os seguintes invariantes dentro das seções críticas:

- Cada jogador possui no máximo três peças após a conclusão de uma colocação; a verificação de vitória ocorre depois da remoção por idade.
- O tabuleiro e as filas referem-se às mesmas peças. Remover atualiza ambos; Troca e Recuo mudam suas casas e preservam a ordem nas filas. Renovar move a peça ao final da fila.
- Cartas são retiradas da mão somente após a validação e aplicação do efeito.
- Contadores de turnos controlam a expiração dos escudos; bloqueios são removidos ao concluir o turno do jogador afetado.
- Reserva, turno atual, colocações restantes e resultado são decididos no servidor.

`obterEstado` cria novos vetores e listas, incluindo cópias dos bloqueios, da mão e do histórico. Depois, o RMI serializa esse objeto para o cliente. Alterar uma resposta recebida não modifica a partida nem expõe a mão do oponente. Os vetores pertencem à resposta enviada ao cliente. As listas de cartas e de histórico são imutáveis.

Os clientes usam polling para atualizar a apresentação. Logo, podem mostrar temporariamente uma versão anterior enquanto uma resposta ainda não chegou; a próxima ação é sempre revalidada contra o estado corrente no servidor.

No Swing, a faixa fixa usa o tempo reportado pelo snapshot. A prévia de colocação e os destinos das cartas também são calculados a partir desse estado. O histórico público aciona os avisos por rodada e posição no histórico. A camada de desenho no tabuleiro deixa mouse e teclado disponíveis. Quando faltam estados intermediários para reconstruir um movimento, o cliente mostra o destaque das casas afetadas. Na reconexão, o histórico já recebido serve como ponto de partida, evitando repetir efeitos antigos.

### 4.6. Evidências de validação e alcance das garantias

A suíte `tests/server/RegrasTest.java` foi executada com **432 verificações aprovadas**, cobrindo regras, autenticação, isolamento de snapshots, efeitos temporários, timeout, abandono e revanche. Na integração RMI, duas threads enviam jogadas concorrentes pelo stub para um turno comum: o teste verifica que apenas uma é aceita e que somente um turno é contabilizado. Outro cenário verifica a execução do scheduler sem consultas de clientes.

O teste `tests/client/GuiTest.java` foi aprovado com dois clientes Swing e servidor RMI real. Ele exercita entrada, falhas de conexão, seleção e leitura, relógio em janela compacta, prévias, efeitos confirmados, resultado, revanche e reconexão. O [roteiro de validação](implementacao-e-testes.md) registra também o teste dos clientes de terminal.

Essas garantias se aplicam à instância única de servidor em memória. A implementação não mantém persistência após encerramento do processo nem coordenação entre réplicas. O contrato também não utiliza identificadores de requisição para deduplicação: uma falha de comunicação não prova que a ação deixou de ser executada. Antes de repetir uma operação após falha, o cliente pode consultar o estado para verificar seu resultado.
