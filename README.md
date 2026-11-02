# Jogo da Velha Multiplayer em Java (RMI / RPC)

Este projeto implementa o clássico **Jogo da Velha (Tic-Tac-Toe)** em Java, executado pelo terminal e compartilhado entre dois jogadores. O objetivo é demonstrar conceitos de **Sistemas Distribuídos**, especialmente **Java RMI (Remote Method Invocation)** e **RPC (Remote Procedure Call)**.

## 🎯 Objetivo do jogo

Alinhar três símbolos iguais — `X` para o Jogador 1 e `O` para o Jogador 2 — na horizontal, vertical ou diagonal em um tabuleiro 3×3.

## 🎮 Como funciona

1. **Registro dos jogadores:** o primeiro jogador conectado é registrado como Jogador 1 (`X`), e o segundo como Jogador 2 (`O`). A partida aceita até dois jogadores simultâneos.
2. **Turnos alternados:** o Jogador 1 começa. O servidor verifica se a jogada foi feita pelo jogador da vez.
3. **Posições do tabuleiro:** as casas são numeradas de `0` a `8`:

   ```text
   0 | 1 | 2
   ---------
   3 | 4 | 5
   ---------
   6 | 7 | 8
   ```

4. **Execução das jogadas:** cada jogador digita no terminal o número de uma casa livre. Se a jogada for válida e estiver no turno correto, o servidor atualiza o estado do tabuleiro.
5. **Atualização do tabuleiro:** os clientes consultam o estado atual do jogo no servidor a cada segundo (*polling*) para exibir as movimentações da partida.

## 🏗️ Arquitetura e comunicação distribuída

A aplicação utiliza **Java RMI** para permitir a comunicação entre os clientes e o servidor.

```text
[Cliente / Jogador] → [Stub (Proxy)] → [RMI Registry] → [Skeleton] → [Servente (JogoServant)]
```

### Componentes da comunicação

1. **Interface remota (`IJogo`):** define os métodos que podem ser chamados remotamente, como `registrarJogador`, `realizarJogada` e `obterEstadoJogo`.
2. **RMI Registry:** serviço de nomes no qual o servidor registra o serviço remoto na porta `1099`, com o nome `JogoService`. O cliente consulta o Registry para localizar o serviço.
3. **Stub (proxy do cliente):** objeto local que representa o serviço remoto. Ao chamar um método, como `realizarJogada`, ele empacota os argumentos (*marshalling*) e envia a requisição pela rede usando TCP.
4. **Skeleton / despachante do servidor:** recebe a requisição, desempacota os parâmetros (*unmarshalling*) e encaminha a chamada ao objeto remoto. Em versões modernas do Java RMI, o despachante é gerenciado pela infraestrutura RMI e não exige necessariamente uma classe Skeleton escrita manualmente.
5. **Servente (`JogoServant`):** objeto remoto que mantém o estado centralizado do tabuleiro, controla os turnos e usa métodos sincronizados (`synchronized`) para ajudar a preservar a consistência do estado compartilhado.

## 🚀 Como executar

Na raiz do repositório, compile todos os fontes:

```bash
javac -d bin src/interfaces/IJogo.java src/server/*.java src/client/*.java src/App.java
```

Em terminais separados, inicie o servidor e dois clientes. O servidor aceita jogadas somente depois que os dois jogadores forem registrados:

```bash
java -cp bin server.ServidorJogo
java -cp bin client.ClienteJogo
java -cp bin client.ClienteJogo
```

Para usar a interface gráfica, execute `client.ClienteJogoGUI` no lugar do cliente de terminal. É possível informar o host como argumento; sem argumento, será usado `localhost`:

```bash
java -cp bin client.ClienteJogoGUI [host]
```

A porta do RMI Registry é `1099` e o serviço se chama `JogoService`. O cliente gráfico atualiza o estado por polling a cada segundo e indica quando está aguardando o segundo jogador. Ao fim da partida, cada jogador pode solicitar uma revanche; o servidor reinicia o tabuleiro quando ambos aceitarem.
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

As máquinas precisam conseguir se comunicar pela mesma rede local. Substitua `192.168.1.50` pelo endereço IPv4 real do servidor. O servidor usa a porta `1099` para o Registry e `1100` para as chamadas RMI do jogo.
## 📌 Observações

- Inicie o servidor antes de abrir os clientes.
- Os comandos acima pressupõem que o Java esteja instalado e configurado no `PATH`.
- O servidor usa a porta `1099` para o RMI Registry, conforme descrito na arquitetura.

## 🖥️ Cliente gráfico (Java Swing)

O cliente gráfico apresenta um tabuleiro 3×3 clicável, identifica o jogador e seu símbolo, mostra o estado da partida e atualiza o tabuleiro por polling a cada segundo. As chamadas RMI ocorrem em segundo plano para manter a interface responsiva; vitórias e empates são identificados visualmente. O cliente aguarda os dois jogadores antes de habilitar jogadas. O cliente de terminal permanece disponível.
