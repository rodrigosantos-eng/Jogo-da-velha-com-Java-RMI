# Jogo da Velha Multiplayer: Regras e Funcionamento

## Contexto

Jogo da velha multiplayer de 2 jogadores, com regras inovadoras para ficar mais divertido, competitivo e interessante. Este documento descreve três mecânicas principais (peças que desaparecem, cartas de poder e timer por jogada) e como elas funcionam do ponto de vista do jogo, decisão por decisão. As seções de alternativas registram o desenho original. A seção **Regras adotadas** consolida o comportamento da versão atual.

---

## 1. Peças que desaparecem

**Regra central:** cada jogador pode ter no máximo 3 peças no tabuleiro. Quando coloca a 4ª, a mais antiga dele sai.

### Como uma partida flui

- Nas 3 primeiras jogadas de cada um, o jogo é igual ao clássico: ninguém perde nada.
- Quando o jogador já tem três peças, cada colocação faz a mais antiga desaparecer. Toda jogada passa a ser uma troca: "o que eu ganho aqui versus o que eu perco ali".
- O tabuleiro fica sempre com no máximo 6 peças, então nunca lota e o empate por tabuleiro cheio deixa de existir.

### O que isso muda na estratégia

- Uma ameaça (duas peças alinhadas) tem prazo de validade. Se a peça mais antiga da linha está para sumir, a ameaça vai junto, então é preciso concretizá-la antes.
- É possível prever o futuro do adversário: se a peça mais antiga dele vai sumir na próxima jogada, sabe-se exatamente que casa vai abrir e que ameaça vai cair. Isso dá a sensação de jogar xadrez em miniatura.
- Jogar numa casa "só para ocupar" fica barato, porque a peça dura pouco.

### Ordem das ações e limite de turnos

1. **A peça antiga some antes ou depois de checar a vitória?** A peça nova entra, a mais antiga sai e então a linha é verificada. Assim a regra é previsível e o jogador sabe que não pode contar com uma peça prestes a sumir.
2. **A casa liberada pode ser usada pelo adversário no mesmo turno?** O adversário só pode usar a casa liberada no próprio turno. O jogador ativo pode reutilizá-la na segunda colocação da Jogada dupla.
3. **E se os dois ficarem em loop infinito?** Jogadores perfeitos podem se neutralizar indefinidamente. Ao completar 30 turnos por jogador sem vitória, a partida termina empatada. Jogar uma carta conta como um turno, inclusive a Jogada dupla. Na prática, jogadores humanos raramente chegam lá, mas a regra evita partidas intermináveis.

### Como o jogador enxerga isso

No Swing, a peça mais antiga recebe a indicação **Mais antiga**. Ao focar uma casa válida com três peças em jogo, a indicação muda para **Sai nesta jogada**. Sem esse aviso, o jogador perde peças sem entender por quê, e a mecânica parece injusta em vez de estratégica. As peças podem ter também um indicador de "idade" (1, 2, 3), para ficar totalmente claro.

---

## 2. Cartas de poder

### Como o jogador as recebe

Antes da partida começar, existe uma fase rápida de escolha. Cada jogador vê quatro versos numerados e escolhe dois. O servidor sorteia quatro cartas distintas entre as sete do baralho e mantém os nomes ocultos até a confirmação. As escolhas são simultâneas e secretas. Isso já cria um mini-jogo: o que o oponente vai levar? Se eu levar Remover, ele levará Escudo?

### Regras de uso

- Usar uma carta consome o turno inteiro (exceto a Jogada dupla). Esse é o custo principal e o que impede o abuso: usar poder é sempre abrir mão de posicionar uma peça.
- Cada carta só pode ser usada uma vez.
- Só uma carta por turno.
- Depois da confirmação, o servidor embaralha as duas cartas e revela a ordem apenas ao dono da mão. A primeira fica disponível após o primeiro turno completo do jogador. O turno de uso consome a carta e reinicia a carga. Depois dele, um novo turno próprio deve terminar para liberar a segunda.
- Quando uma carta é usada, ela é revelada para os dois, então ambos sabem o que já foi gasto.

### Informação oculta

Cada jogador vê as próprias cartas, e o adversário só vê quantas cartas restam na mão, não quais. Isso abre espaço para blefe: se ele ainda tem uma carta guardada e você não sabe qual é, toda jogada dele passa a ser suspeita.

### Detalhe de cada carta

| Carta | O que faz exatamente | Regras e limites |
|---|---|---|
| **Remover** | Apaga uma peça do adversário no tabuleiro | Não funciona em peça com Escudo. A casa fica livre imediatamente, e o adversário tem uma peça a menos na fila (o que o ajuda a não ser forçado a perder outra por idade tão cedo, algo a considerar no balanceamento) |
| **Bloqueio** | Escolhe uma casa vazia; o adversário não pode jogar nela no próximo turno | Dura só 1 turno. Ideal para impedir uma vitória iminente, e a casa recebe uma indicação de bloqueio |
| **Escudo** | Protege uma das suas peças de Remover e Troca durante os 3 turnos completos seguintes | Não impede que a peça suma por idade. Isso mantém a regra base intacta e dá peso à decisão de qual peça proteger |
| **Troca** | Troca de lugar uma peça sua com uma do adversário | Os dois alvos devem estar sem Escudo. Cada peça mantém sua idade original. Linhas formadas são verificadas para os dois jogadores |
| **Jogada dupla** | Coloca duas peças seguidas no mesmo turno | A ativação mantém o turno aberto para as duas colocações. O desaparecimento por idade ocorre antes da verificação de vitória em cada colocação. Uma vitória encerra a dupla imediatamente |
| **Recuo** | Move uma peça própria para uma casa vazia e não bloqueada | Mantém sua idade e o escudo, se houver. Encerra o turno e pode completar uma linha |
| **Renovar** | Torna uma peça própria a mais recente | Mantém a posição e o escudo, se houver. Encerra o turno |

### Caso especial da Troca

Se, depois de trocar, surgir uma linha de 3 para o adversário, quem ganha? Vence quem formou a única linha, mesmo que seja o adversário. Se a Troca formar linhas para os dois, a partida termina empatada. É um risco real de quem usa a carta, e isso é bom, porque cria jogadas ousadas e momentos de "ele fez isso mesmo?".

### Equilíbrio

A carta mais perigosa é a Jogada dupla, porque pode criar duas ameaças de uma vez. Se nos testes ela dominar, as correções mais simples são: só poder usá-la depois do turno 6, ou impedir que a segunda peça complete uma vitória.

---

## 3. Timer por jogada

### O problema que ele resolve

Sem timer, o jogo pode ter jogadores que pensam por minutos, e partidas ranqueadas ficam lentas. Com o desaparecimento de peças e as cartas, há mais coisas a calcular, então o tempo vira parte da estratégia.

### Três formatos possíveis

1. **Tempo fixo por jogada (ex.: 12 segundos).** Simples, e todo mundo entende. O ponto fraco é que cada jogada vale o mesmo, mesmo quando uma é muito mais complexa que as outras.
2. **Banco de tempo (ex.: 60 segundos por jogador na partida inteira, como no xadrez).** O jogador decide onde gastar o tempo: joga rápido nas jogadas óbvias e guarda tempo para os momentos críticos. É o mais estratégico e o mais indicado para jogo competitivo, mas pode assustar iniciantes.
3. **Híbrido: tempo fixo + reserva.** Cada jogada tem 8 segundos. Estourou? Gasta da reserva (ex.: 30 segundos no total). Acabou a reserva? Jogada automática.

**Recomendação:** o híbrido, acessível para quem joga casual e profundo para quem joga competitivo.

### O que acontece quando o tempo acaba

- **Perder a vez:** o turno é pulado. É suave, mas permite que o jogador "passe" de propósito.
- **Jogada aleatória:** o jogo escolhe uma casa livre. É a mais tensa e a mais comum, mas pode destruir uma partida inteira por causa de um piscar de olhos.
- **Jogada "segura":** o jogo escolhe a casa menos prejudicial (por exemplo, a que bloqueia uma ameaça, se existir). É mais justa, mas exige lógica extra.

Para um primeiro lançamento, a jogada aleatória costuma ser suficiente.

### Detalhes que fazem diferença na experiência

- O relógio começa quando o servidor inicia o turno. O Swing apresenta o estado recebido com efeitos visuais breves. A próxima ação fica disponível conforme a fase e o turno do servidor.
- Os dois jogadores veem o relógio do outro, para saber quando o adversário está pressionado.
- Nos últimos 3 segundos há aviso visual e sonoro.
- Se alguém desconecta, a partida e o relógio continuam. O jogador pode reconectar com seu token privado antes de completar 45 segundos sem contato. A ausência após esse prazo resulta em abandono. Sem essa regra, uma queda de internet vira uma forma de fugir de uma derrota.
- Usar carta e pensar em usar carta também gastam tempo, então a pressão do relógio pesa mais nas decisões complexas.

---

## Como as três juntas formam uma partida

1. **Sala e escolha:** os dois entram na sala e fazem a escolha secreta das 2 cartas.
2. **Quem começa:** sorteio na primeira partida. Nas revanches, quem perdeu começa. Depois de um empate, alterna-se quem inicia.
3. **Fase de abertura:** cada jogador começa com uma colocação normal. Ao concluir seu primeiro turno, carrega a primeira carta para a próxima vez que jogar.
4. **Fase de meio de jogo:** o tabuleiro começa a girar, com peças sumindo, cartas entrando em cena e o relógio apertando. É o coração do jogo.
5. **Final:** vitória por linha de 3 ou por abandono. Linhas simultâneas após Troca, abandono no mesmo instante e limite de turnos resultam em empate. O esgotamento do relógio do turno aciona uma colocação automática. A revanche começa após um pedido de cada jogador e abre uma nova seleção de cartas.

### Exemplo de momento "uau"

O jogador tem peças nos cantos 1 e 3, e a casa 2 completaria a linha. O adversário bloqueia a casa 2 jogando nela. A peça mais antiga do jogador está prestes a sumir, então a ameaça vai acabar. Ele usa a carta Troca, trocando a sua peça no centro com a do adversário na casa 2. Agora a linha 1-2-3 é dele, e ele vence antes que ela caia. Esse tipo de virada, que não existe no jogo clássico, é o que torna a partida memorável.

---

## Regras adotadas

1. **Relógio híbrido.** Cada turno tem 8 segundos gratuitos. O tempo adicional sai da reserva individual de 30 segundos para toda a partida. Ao vencer o prazo, o servidor escolhe uma casa válida ao acaso. Se uma Jogada dupla tiver sido ativada, o servidor completa apenas as colocações pendentes enquanto a partida continuar.
2. **Escolha secreta de cartas.** Cada jogador recebe quatro cartas distintas, escolhe duas e confirma uma vez. A ordem de uso é sorteada e revelada ao dono da mão antes da primeira jogada. Depois da revelação, cada jogador confirma que leu sua mão. O relógio começa quando os dois estiverem prontos. Os descartes ficam ocultos. Cada carta é descartada ao ser usada e revelada no histórico público.
3. **Limite com empate.** A partida termina empatada ao completar 30 turnos por jogador, preservando a vitória por linha na última ação.

Os comandos de execução estão no [README](../README.md). O [roteiro de validação](implementacao-e-testes.md) descreve os cenários de teste.
