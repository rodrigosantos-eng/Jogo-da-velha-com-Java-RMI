# Jogo da Velha Multiplayer em Java (RMI)

Este projeto implementa o clássico **Jogo da Velha (Tic-Tac-Toe)** em Java, compartilhado entre dois jogadores que podem usar o **terminal** ou uma **interface gráfica Swing**. O objetivo é demonstrar conceitos de **Sistemas Distribuídos**, especialmente **Java RMI (Remote Method Invocation)**.

## 🎯 Objetivo do jogo

Alinhar três símbolos iguais — `X` para o Jogador 1 e `O` para o Jogador 2 — na horizontal, vertical ou diagonal em um tabuleiro 3×3.

## 🎮 Como funciona

1. **Registro dos jogadores:** ao conectar, o cliente chama `registrarJogador`. O primeiro jogador recebe o ID 1 (`X`) e o segundo recebe o ID 2 (`O`). Uma terceira tentativa recebe `-1` (partida cheia).
2. **Turnos alternados:** o Jogador 1 começa. O servidor só aceita a jogada do jogador da vez e somente depois que os dois jogadores estiverem registrados.
3. **Posições do tabuleiro:** as casas são numeradas de `0` a `8`:

   ```text
   0 | 1 | 2
   ---------
   3 | 4 | 5
   ---------
   6 | 7 | 8
   ```

4. **Execução das jogadas:** o jogador escolhe uma casa (digitando o número no terminal ou clicando na GUI). O servidor valida a jogada (partida não encerrada, vez do jogador, posição dentro do tabuleiro e casa livre). Se for válida, atualiza o tabuleiro e passa o turno.
5. **Atualização do tabuleiro:**
   - **GUI:** consulta o estado automaticamente a cada segundo (*polling*).
   - **Terminal:** consulta o estado após cada jogada e quando o usuário digita `-1`; não há atualização automática.
6. **Revanche:** quando a partida termina (vitória ou empate), cada jogador pode chamar `solicitarReinicio`. O servidor limpa o tabuleiro, devolve o turno ao Jogador 1 e começa nova rodada quando os dois aceitam.

## 🏗️ Arquitetura e comunicação distribuída

A aplicação segue o modelo cliente-servidor e utiliza **Java RMI** para a comunicação.

O **RMI Registry** é criado dentro do próprio processo do servidor, na porta `1099`. O objeto remoto `JogoServant` é exportado na porta `1100`.

Ao iniciar, o servidor registra o objeto no Registry. Ao conectar, o cliente consulta o Registry uma única vez:

```text
Servidor:  JogoServant ──rebind("JogoService")──► RMI Registry (porta 1099)

Cliente:   1. lookup("JogoService") ──► RMI Registry
           2. Registry devolve o stub ──► Cliente
           3. Cliente ──(stub → RMI/JRMP sobre TCP, porta 1100)──► JogoServant
```

Depois do lookup, todas as chamadas vão direto do stub ao `JogoServant`. **O Registry não participa de cada jogada.**

### Componentes da comunicação

1. **Interface remota (`IJogo`):** define os métodos que podem ser chamados remotamente:
   - `registrarJogador(String nome)`: registra o jogador e retorna seu ID (ou `-1` se a partida estiver cheia);
   - `realizarJogada(int jogadorId, int posicao)`: executa a jogada e retorna `true` se for válida;
   - `obterEstadoJogo()`: retorna o estado atual (jogadores conectados, turno, pedidos de revanche e tabuleiro);
   - `solicitarReinicio(int jogadorId)`: registra o pedido de revanche; reinicia quando ambos aceitarem.
2. **RMI Registry:** serviço de nomes no qual o servidor registra o serviço remoto sob o nome `JogoService`, na porta `1099`. O cliente o consulta apenas para localizar o serviço.
3. **Stub (proxy do cliente):** objeto local que representa o serviço remoto. Ao chamar um método, como `realizarJogada`, ele empacota os argumentos (*marshalling*) e envia a requisição pela rede usando TCP.
4. **Despachante do servidor:** recebe a requisição, desempacota os parâmetros (*unmarshalling*) e encaminha a chamada ao objeto remoto. Nas versões atuais do Java, esse despacho é gerenciado pelo runtime do RMI e não exige uma classe Skeleton escrita manualmente.
5. **Servente (`JogoServant`):** objeto remoto que mantém o estado centralizado do tabuleiro, controla os turnos e usa métodos `synchronized` para preservar a consistência do estado compartilhado.

## 🚀 Como executar

Na raiz do repositório, compile os fontes:

```bash
javac -d bin src/interfaces/IJogo.java src/server/*.java src/client/*.java
```

Em terminais separados, inicie o servidor e depois os dois clientes (o servidor deve ser iniciado primeiro):

```bash
java -cp bin server.ServidorJogo
java -cp bin client.ClienteJogo
java -cp bin client.ClienteJogo
```

No cliente de terminal, informe o nome e depois digite uma posição de `0` a `8` para jogar, ou `-1` para apenas atualizar o estado. **O cliente de terminal conecta sempre em `localhost`.**

Para usar a interface gráfica, execute `client.ClienteJogoGUI` no lugar do cliente de terminal. É possível informar o host como argumento; sem argumento, será usado `localhost`:

```bash
java -cp bin client.ClienteJogoGUI [host]
```

A GUI atualiza o estado por polling a cada segundo, indica quando está aguardando o segundo jogador e libera as jogadas somente quando os dois estão conectados. Ao fim da partida, cada jogador pode solicitar uma revanche.

### Executar os dois clientes na mesma máquina

1. Compile os fontes uma vez com o comando acima.
2. Em um terminal, inicie o servidor:

   ```bash
   java -cp bin server.ServidorJogo
   ```

3. Abra outros dois terminais e execute em cada um:

   ```bash
   java -cp bin client.ClienteJogoGUI
   ```

### Executar em máquinas diferentes na mesma LAN

Nesse cenário, use o cliente gráfico, que aceita o host como argumento.

1. Compile o projeto nas máquinas que executarão o servidor e os clientes.
2. Na máquina do servidor, execute `ipconfig` e anote o endereço IPv4 da interface conectada à rede, por exemplo `192.168.1.50`.
3. Libere conexões TCP de entrada nas portas `1099` (Registry RMI) e `1100` (objeto remoto) no firewall da máquina do servidor.
4. Inicie o servidor anunciando esse IPv4:

   ```bash
   java -Djava.rmi.server.hostname=192.168.1.50 -cp bin server.ServidorJogo
   ```

5. Em cada máquina cliente, execute a GUI passando o IPv4 do servidor:

   ```bash
   java -cp bin client.ClienteJogoGUI 192.168.1.50
   ```

As máquinas precisam conseguir se comunicar pela mesma rede local. Substitua `192.168.1.50` pelo endereço IPv4 real do servidor.

## 📌 Observações

- Inicie o servidor antes de abrir os clientes.
- Os comandos acima pressupõem que o Java esteja instalado e configurado no `PATH`.
- A partida aceita apenas dois jogadores; para jogar de novo depois de encerrar um cliente, reinicie o servidor.
- O arquivo `App.java` gerado pelo template do VS Code não faz parte do jogo e pode ser removido.

## 🖥️ Cliente gráfico (Java Swing)

O cliente gráfico apresenta um tabuleiro 3×3 clicável, identifica o jogador e seu símbolo, mostra o estado da partida e atualiza o tabuleiro por polling a cada segundo. As chamadas RMI ocorrem em segundo plano (`SwingWorker`) para manter a interface responsiva; vitórias e empates são identificados visualmente. O cliente aguarda os dois jogadores antes de habilitar jogadas. O cliente de terminal permanece disponível.
