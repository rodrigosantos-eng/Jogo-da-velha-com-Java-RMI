# Jogo da Velha Multiplayer em Java RMI

Dois jogadores, tabuleiro 3x3, peças que desaparecem, sete tipos de cartas e relógio híbrido. Clientes Swing e terminal usam o mesmo servidor autoritativo.

## Regras implementadas

- Cada jogador mantém até três peças. Uma nova colocação que exceda esse máximo remove a peça mais antiga **antes** de verificar a vitória. Idade 1 indica a mais antiga; 3, a mais recente. Não existe empate por tabuleiro cheio.
- Cada jogador recebe quatro cartas fechadas distintas, sorteadas entre sete, e escolhe duas pela posição. O servidor embaralha as duas e revela a ordem ao próprio jogador. O adversário vê somente a quantidade restante; cartas usadas aparecem no histórico público.
- A primeira carta é liberada após o primeiro turno completo de quem a escolheu. Depois de usá-la, conclua mais um turno próprio para liberar a segunda. Exceto Jogada dupla, uma carta ocupa todo o turno. Cada carta é usada uma única vez; ações inválidas não consomem cartas nem reiniciam o relógio.
- **Remover** apaga uma peça adversária. **Bloqueio** impede uma colocação na casa escolhida durante o próximo turno do adversário. **Escudo** protege uma peça própria contra Remover e Troca pelos três turnos seguintes. **Troca** permuta peças de jogadores diferentes, mantendo as idades. **Recuo** move uma peça própria para uma casa vazia e sem bloqueio aplicável, mantendo a idade. **Renovar** torna uma peça própria a mais recente sem movê-la. **Jogada dupla** permite até duas colocações no mesmo turno, com verificação de vitória após cada uma.
- Cada turno tem 8 segundos gratuitos e acesso à reserva individual de 30 segundos para toda a partida. Ao esgotar o prazo, o servidor coloca aleatoriamente em casa válida. Uma dupla já ativada completa automaticamente somente as colocações pendentes. A reserva não se renova nos próximos turnos.
- Relógios e reservas são públicos. Há aviso visual e sonoro nos últimos três segundos. No Swing, a faixa de turno permanece visível durante a rolagem. O aviso central e os efeitos de cartas acompanham o relógio do servidor e deixam os controles disponíveis.
- Sem contato por 45 segundos, o jogador perde por abandono; pode reconectar antes disso com seu token privado. Enquanto estiver ausente, o relógio e as jogadas automáticas continuam. Os clientes enviam consultas periódicas mesmo sem interação.
- O primeiro jogador é sorteado na primeira partida. Em revanche, o perdedor começa. Após empate, alterna-se o jogador inicial. A revanche exige os dois pedidos e reinicia seleção, cartas, peças, efeitos, contadores e reservas.
- Há empate após 30 turnos completos de cada jogador ou se uma Troca completar linhas para ambos. Se apenas o oponente completar uma linha na Troca, ele vence.

As regras e alternativas de design estão em [docs/jogo-da-velha-multiplayer-regras.md](docs/jogo-da-velha-multiplayer-regras.md). As escolhas que resolvem alternativas e divergências estão em [docs/implementacao-e-testes.md](docs/implementacao-e-testes.md).

## Executar

Requer JDK 21 (`java` e `javac` no PATH). O cliente Swing requer uma sessão gráfica. Na raiz, compile os fontes. Em Bash, use:

```bash
javac -encoding UTF-8 -d build src/interfaces/*.java src/server/*.java src/client/*.java
```

No PowerShell, use:

```powershell
$fontes = Get-ChildItem -Path src -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName
javac -encoding UTF-8 -d build $fontes
```

Abra três terminais. No primeiro, execute o servidor; nos outros dois, um cliente em cada:

```powershell
java -cp build server.ServidorJogo
java -cp build client.ClienteJogoGUI
java -cp build client.ClienteJogoGUI
```

Em janelas estreitas, os painéis ficam empilhados. A faixa de turno, tempo e próxima ação permanece visível ao rolar até as cartas.

Na interface gráfica, um aviso breve no tabuleiro identifica quem usou cada habilidade. Cada habilidade tem um efeito visual breve nas casas afetadas, e os controles continuam disponíveis durante o aviso. Se faltar um estado intermediário, as casas recebem apenas o destaque.

Na interface gráfica:

1. Na tela inicial, selecione **Entrar**, informe seu nome e confirme o endereço do servidor. Na tela de sorteio, use **Ver guia das habilidades** para explorar as sete cartas e use **Rever efeito** para repetir uma demonstração. Volte ao sorteio, escolha dois versos numerados e pressione **Confirmar · 2/2**. Clique novamente em uma carta marcada para trocá-la antes de confirmar. As duas cartas viram em sequência, com efeito, dica e ordem de uso. Clique em **Já li minhas habilidades**. O relógio começa após os dois jogadores confirmarem a leitura. Use **Movimento reduzido** para pular as animações da tela.
2. No seu turno, clique numa casa para colocar. Cada casa mostra sua posição (0 a 8), idade, escudo e bloqueio. Os perfis mostram quem joga com X e O, a quantidade de peças e a reserva de tempo. Passe o mouse ou use Tab numa casa válida para ver a prévia. Com três peças, a que vai sair recebe a etiqueta **Sai nesta jogada**.
3. Para usar Remover, Bloqueio ou Escudo, acompanhe as barras animadas de X e O no painel **Suas cartas**. Clique no contador para entender a carga individual. Quando a próxima carta estiver pronta, clique nela na sua vez e escolha um alvo destacado. Passe o mouse sobre a carta para ver uma sugestão de uso. Em Troca ou Recuo, escolha a peça de origem e depois um dos destinos destacados. Para voltar à colocação normal, clique em **Cancelar uso da carta** ou pressione Esc antes de escolher o alvo final.
4. Use o botão de Jogada dupla e clique em duas casas válidas. O relógio continua correndo durante a escolha dos alvos.
5. Ao terminar, consulte o resultado e o motivo junto ao tabuleiro final. Um jogador clica em **Pedir revanche** e o outro em **Aceitar revanche**. As novas cartas são escolhidas antes de jogar novamente.

O terminal também aceita host e token, e consulta o servidor automaticamente:

```powershell
java -cp build client.ClienteJogo
```

Comandos de exemplo (use somente cartas da sua mão e alvos válidos):

```text
e 1 3                 escolhe as cartas fechadas nas posições 1 e 3
p                     confirma que já leu as cartas reveladas
j 4                    coloca na casa 4 (digitar apenas 4 também funciona)
c REMOVER 0            remove peça adversária da casa 0
c BLOQUEIO 5           bloqueia a casa vazia 5
c ESCUDO 4             protege sua peça na casa 4
c TROCA 4 0            troca sua peça em 4 com a adversária em 0
c RECUO 4 6            move sua peça de 4 para 6, mantendo a idade
c RENOVAR 4            torna sua peça em 4 a mais recente
c JOGADA_DUPLA         ativa a dupla; depois envie duas jogadas j CASA
r                      pede revanche
estado                 consulta estado imediatamente
q                      sai; o prazo de abandono continua no servidor
```

## Reconectar e jogar pela rede

Copie o **token privado** exibido em **Minha sessão** na GUI ou na saída do terminal. Na tela inicial, selecione **Reconectar**, confirme o servidor e cole o token privado. Para recuperar a sessão, abra um cliente com o host e o token:

```powershell
java -cp build client.ClienteJogoGUI localhost SEU_TOKEN
java -cp build client.ClienteJogo localhost SEU_TOKEN
```

Na reconexão, o token recupera o mesmo jogador, a mão e a confirmação de leitura. Reconectar depois do prazo não desfaz um abandono já registrado. O estado fica em memória e se perde ao encerrar o servidor. Não compartilhe o token nem o inclua em capturas públicas.

Em LAN, use o IPv4 do servidor no lugar de `localhost`, libere TCP 1099 e 1100 no firewall e inicie o servidor anunciando seu endereço:

```powershell
java -Djava.rmi.server.hostname=192.168.1.50 -cp build server.ServidorJogo
java -cp build client.ClienteJogoGUI 192.168.1.50
```

Substitua o IP pelo endereço real. Registry na porta 1099 localiza `JogoService`; chamadas seguintes usam diretamente o objeto exportado na porta 1100. Compile servidor e clientes a partir da mesma revisão para usar o mesmo contrato RMI.

## Testes automatizados

```bash
javac -encoding UTF-8 -d build src/interfaces/*.java src/server/*.java src/client/*.java tests/server/*.java tests/client/*.java
java -cp build server.RegrasTest
java -cp build client.GuiTest
```

Para compilar também os testes no PowerShell, amplie a lista de fontes:

```powershell
$fontes = Get-ChildItem -Path src,tests -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName
javac -encoding UTF-8 -d build $fontes
```

Em Linux com Xvfb instalado, o teste Swing também pode ser executado com `xvfb-run -a java -cp build client.GuiTest`.

O primeiro comando de teste verifica regras com relógio controlado e integração TCP/JRMP, sem esperar 45 segundos reais. O teste Swing abre e fecha janelas automaticamente e exige ambiente gráfico com as portas 1099 e 1100 livres: encerre seu servidor antes de executá-lo. O roteiro manual completo e a cobertura estão em [docs/implementacao-e-testes.md](docs/implementacao-e-testes.md).

## Código

Para estudar a arquitetura e seguir uma jogada de ponta a ponta, leia o [guia técnico de estudo em PDF](docs/guia-tecnico-de-estudo.pdf).

- `interfaces`: contrato RMI, cartas, sessão e snapshot privado do jogador.
- `server/Partida.java`: motor das regras com relógio monotônico e sorteio injetáveis para testes.
- `server/JogoServant.java`: serializa ações concorrentes e atualiza prazos a cada 100 ms, inclusive sem consultas dos clientes.
- `client`: interface Swing com chamadas em segundo plano, terminal com heartbeat e apresentação compartilhada.
- `tests`: testes executáveis sem bibliotecas externas.

Use o diretório `build` para executar as classes recompiladas nesta revisão. O VS Code também usa esse diretório como saída. Para seguir os comandos deste guia, recompile os fontes em `build` antes de executar.
