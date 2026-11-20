# Decisões da implementação e roteiro de validação

## Decisões sobre o documento de design

O [documento de regras](jogo-da-velha-multiplayer-regras.md) registra as alternativas de projeto e as regras adotadas. A tabela detalha as decisões verificadas nesta implementação.

| Tema | Comportamento adotado |
|---|---|
| Temporizador | Híbrido: 8 s por turno + reserva individual de 30 s por partida |
| Esgotamento | Jogada aleatória válida; não é derrota imediata. É a opção recomendada para o primeiro lançamento. A menção genérica a vitória por tempo no fluxo final não se aplica a este formato |
| Seleção | Oferta aleatória de 4 cartas distintas dentre os 7 tipos; escolha privada de 2 com ordem sorteada na confirmação |
| Carga de cartas | A primeira carta fica pronta após um turno próprio. Depois de usar a primeira, conclua outro turno próprio para carregar a segunda. A ordem é sorteada após a escolha |
| Limite | Empate ao completar 30 turnos por jogador. Um turno com carta conta; uma dupla conta uma vez. Uma vitória na última jogada tem prioridade sobre o empate |
| Escudo | Vale pelos próximos 3 turnos globais completos após o turno de uso. Turnos de carta também contam; duas colocações da dupla contam um turno |
| Bloqueio | Vale durante todo o próximo turno do oponente, inclusive ambas as colocações da dupla. Expira também se o oponente gastar o turno com carta |
| Troca com duas linhas | Empate se ambos ficarem com linha ao mesmo tempo; se apenas um tiver linha, ele vence, mesmo sendo o oponente |
| Reconexão | 45 s desde o último contato autenticado; relógio continua. Ambos ausentes com o mesmo prazo: empate. Prazos diferentes: perde quem abandonar primeiro |
| Revanche após empate | Alterna o jogador que começou a rodada anterior |
| Animações | O Swing anima embaralhamento, revelação, colocações e efeitos de cartas. O servidor inicia o primeiro turno após as duas confirmações de leitura e comanda os prazos dos turnos seguintes |

A quarta colocação remove a peça mais antiga somente quando há mais de três peças na fila atual. Depois de Remover, a próxima colocação pode completar novamente três peças sem expulsar outra. Não se pode colocar em uma casa ocupada contando que ela será liberada pela própria jogada; a validação ocorre antes da colocação. Durante uma dupla, a segunda colocação pode usar uma casa que a primeira liberou, respeitando bloqueios.

## Garantias no servidor

O servidor decide legalidade, fases, sorteios, reserva, expiração de efeitos e resultado. O servidor calcula a vitória e o tempo a partir das ações recebidas. Chamadas concorrentes e a atualização periódica de tempo usam o mesmo monitor de sincronização.

Cada operação exige um token de sessão imprevisível. `obterEstado` devolve apenas a quantidade de cartas fechadas antes da escolha e a mão do solicitante após confirmar, quantidade de cartas do oponente e histórico de cartas reveladas; não há endpoint público que entregue as duas mãos. Snapshots são cópias e não alteram o motor. O heartbeat vem do polling automático dos dois clientes, mesmo enquanto o terminal espera entrada.

O timeout é processado antes de uma ação recebida fora do prazo; uma ação inválida ou o início da dupla não reinicia o relógio. O consumo da reserva é o excesso sobre os 8 s, inclusive ao usar cartas. O scheduler mantém o jogo avançando mesmo sem chamadas remotas; a linha do tempo é processada na ordem de prazos de jogada e abandono.

## Interface Swing

- **Entrada e reconexão.** Use nome e servidor para entrar ou token privado e servidor para reconectar. Campos obrigatórios são validados antes da chamada RMI. Se o servidor estiver indisponível ou o token for inválido, o formulário exibe a causa e oferece **Tentar novamente**. Durante a partida, a interface sinaliza a perda de conexão e continua consultando a sessão.
- **Sorteio e leitura.** A tela de sorteio mostra quatro versos numerados, um contador de escolhas e uma opção de movimento reduzido. O guia animado explica as sete habilidades sem identificar as cartas sorteadas. Após confirmar a escolha, as duas cartas são reveladas em ordem. O relógio espera a leitura de ambos.
- **Turno e alvos.** A faixa fixa mostra de quem é a vez, o tempo e a próxima ação. O foco de teclado e o mouse mostram uma prévia em casas válidas. Com três peças, a mais antiga recebe a indicação **Sai nesta jogada**. Troca e Recuo destacam a origem e os destinos válidos.
- **Feedback e resultado.** O aviso central e os efeitos de carta são disparados pelo histórico confirmado. Durante o efeito, o jogador pode continuar jogando. Se o cliente perder um estado intermediário, o feedback se resume ao destaque das casas. A tela de resultado mostra o motivo, a linha vencedora quando houver e o estado do pedido de revanche, com o tabuleiro final disponível para consulta.

## Validação automatizada

Execute a partir da raiz. Para PowerShell, consulte os comandos de compilação do [README](../README.md).

```bash
javac -encoding UTF-8 -d build src/interfaces/*.java src/server/*.java src/client/*.java tests/server/*.java tests/client/*.java
java -cp build server.RegrasTest
java -cp build client.GuiTest
```

`RegrasTest` cobre registro, sorteio inicial, autenticação, seleção e privacidade, ações ilegais, FIFO, remoção antes de vitória, as sete cartas, validade dos escudos/bloqueios, vitória do adversário em Troca, empate por linhas simultâneas, vitória em ambas as colocações da dupla, tempo gratuito/reserva, timeout, reconexão, abandono, limite de turnos e reinicialização de revanche. Inclui chamadas concorrentes através de stubs RMI reais e isolamento de snapshots serializados. Usa relógio injetado; não precisa aguardar os prazos reais.

`GuiTest` cobre entrada, servidor indisponível, token inválido, reconexão, perda de conexão durante a partida, sorteio e leitura, resultado e revanche. Também verifica a largura compacta de 440 × 400, a faixa fixa, as prévias e uma jogada durante o aviso de habilidade. Use `java -cp build client.GuiTest SEMENTE` para repetir um cenário específico. As sementes 0, 1, 2, 3, 4, 7 e 66 exercitam Bloqueio, Remover, Recuo, Jogada dupla, Escudo, Renovar e Troca, respectivamente.

Para rodar `GuiTest`, deixe as portas 1099 e 1100 livres e use uma sessão gráfica ou Xvfb.

## Roteiro manual

1. Compile e abra um servidor e duas GUIs conforme o README. Use **Entrar** com o nome e endereço do servidor. Cada jogador deve ver quatro versos numerados sem nomes. O guia apresenta as sete habilidades sem indicar o sorteio. Clique em duas cartas em cada janela, confira a contagem 2/2 e confirme. Só as duas selecionadas são reveladas, na ordem sorteada. Após a revelação, clique em **Já li minhas habilidades** nas duas janelas para iniciar o relógio.
2. Para conferir vitória/revanche: quem começar joga 0, o outro 3, primeiro 1, outro 4, primeiro 2. Ambos veem o resultado individual, o motivo e a linha vencedora. Clique em **Pedir revanche** em uma janela e em **Aceitar revanche** na outra; há nova seleção e o perdedor começa.
3. Para conferir envelhecimento, em nova rodada faça a sequência de casas **0, 1, 2, 3, 7, 8**, alternando conforme o turno sorteado. Não importa se X ou O começou. Cada jogador terá três peças e sua primeira carta disponível. O primeiro joga 4: sua peça em 0 desaparece, 2 passa a idade 1 e 4 a idade 3.
4. Para conferir cartas, use revanches e escolha dois versos e, depois da confirmação, confira se a habilidade desejada foi revelada. Recrie a abertura do passo 3 antes de cada cenário:
   - Recuo: escolha uma peça própria e uma casa vazia sem bloqueio. Confira se a idade acompanhou a peça.
   - Renovar: escolha uma peça própria e confirme que ela ganha a idade mais alta sem mudar de casa.
   - Remover: no turno seguinte à sequência inicial, apague a peça adversária de 1; a casa fica livre, a mão diminui e o adversário vê o evento. Ele pode colocar em 6 sem perder a peça de 3, pois sua fila estava com duas.
   - Bloqueio: bloqueie a casa vazia 4; o adversário não consegue colocar nela. Depois de ele jogar em outra casa válida, a marca some.
   - Escudo: proteja sua peça em 2; Remover/Troca do adversário contra ela são recusadas. O contador diminui a cada turno completo. Protegendo 0 e depois colocando uma quarta peça própria, 0 some mesmo com escudo.
   - Troca: troque sua peça de 0 com a adversária de 1; ambas continuam com idade 1. Em outra rodada, troque 7 com 1: o jogador que começou ganha a linha 0-1-2.
   - Jogada dupla: ative e coloque em 4 e depois 5; a vez fica com você até a segunda colocação, 0 desaparece na primeira e 2 na segunda. Não é possível usar outra carta no meio.
5. Para conferir o relógio, deixe as duas janelas abertas e não jogue. Nos primeiros 8 s a reserva permanece em 30 s; depois diminui. Ao atingir o prazo total inicial de 38 s, surge uma jogada automática, a reserva daquele jogador fica em zero e muda o turno. Em seus turnos posteriores, ele só terá os 8 s gratuitos. Confira o aviso em âmbar e o sinal sonoro nos últimos 3 s (o áudio depende da configuração do sistema).
6. Copie o token privado, feche uma janela e reabra em até 45 s pela tela de entrada ou com `java -cp build client.ClienteJogoGUI localhost SEU_TOKEN`. O jogador, mão e tabuleiro são preservados; o tempo não é restaurado. Repita deixando a janela fechada por mais de 45 s: o oponente vê vitória por abandono, salvo se uma vitória por linha já tiver encerrado a partida antes.
7. Reduza a janela para 440 × 400. Confirme que a faixa continua visível ao rolar até as cartas. Em uma casa livre, teste a prévia com mouse e Tab.
8. Para conferir o terminal junto à GUI, abra um de cada e use os comandos do README. O terminal continua conectado e o relógio continua sendo atualizado enquanto você não digita.

Para testes determinísticos de cartas específicas, limite de 60 turnos e timeout sem depender de sorteios/esperas, use `RegrasTest`. Para testar LAN, siga os passos de IPv4 e firewall do README; a execução automatizada local não comprova conectividade entre máquinas diferentes.

## Resultado da validação

- Compilação dos fontes e testes com OpenJDK 21.0.13.1, UTF-8 e `-Xlint:all` concluída sem avisos.
- `server.RegrasTest` passou com **432 verificações**, incluindo seleção privada, ordem e recarga das cartas, envelhecimento, sete cartas, relógio com avanço simulado, abandono, empate, revanche, concorrência por RMI e scheduler.
- `client.GuiTest` passou sob Xvfb com dois clientes Swing, seleção, vitória, revanche, reconexão e efeito de carta visível ao adversário.
- Uma validação de processo separado executou `server.ServidorJogo` e dois clientes de terminal. Ambos escolheram cartas, completaram a abertura e receberam o histórico público de uma carta usada. A reconexão de um cliente manteve sua sessão e o histórico.
- O aviso sonoro depende da sessão gráfica ou do terminal. A percepção do áudio e a conectividade entre computadores na LAN ficam no roteiro de validação manual.
