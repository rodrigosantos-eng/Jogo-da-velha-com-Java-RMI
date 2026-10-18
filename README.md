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

Execute os comandos abaixo no diretório que contém os arquivos `.java`.

### 1. Compilar os arquivos

```bash
javac *.java
```

### 2. Iniciar o servidor

Em um terminal, execute:

```bash
java ServidorJogo
```

### 3. Iniciar os clientes

Abra **dois terminais separados** e execute em cada um:

```bash
java ClienteJogo
```

## 📌 Observações

- Inicie o servidor antes de abrir os clientes.
- Os comandos acima pressupõem que o Java esteja instalado e configurado no `PATH`.
- O servidor usa a porta `1099` para o RMI Registry, conforme descrito na arquitetura.
