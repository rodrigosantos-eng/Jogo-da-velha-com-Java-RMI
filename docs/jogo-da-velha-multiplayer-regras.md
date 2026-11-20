# Jogo da Velha Multiplayer: Regras e Funcionamento

## Contexto

Jogo da velha multiplayer de 2 jogadores, com regras inovadoras para ficar mais divertido, competitivo e interessante. Este documento descreve três mecânicas principais (peças que desaparecem, cartas de poder e timer por jogada) e como elas funcionam do ponto de vista do jogo, decisão por decisão. O foco é o design das regras, não a implementação.

---

## 1. Peças que desaparecem

**Regra central:** cada jogador pode ter no máximo 3 peças no tabuleiro. Quando coloca a 4ª, a mais antiga dele sai.

### Como uma partida flui

- Nas 3 primeiras jogadas de cada um, o jogo é igual ao clássico: ninguém perde nada.
- A partir da 4ª jogada, toda peça colocada custa uma peça antiga. Toda jogada passa a ser uma troca: "o que eu ganho aqui versus o que eu perco ali".
- O tabuleiro fica sempre com no máximo 6 peças, então nunca lota e o empate por tabuleiro cheio deixa de existir.

### O que isso muda na estratégia

- Uma ameaça (duas peças alinhadas) tem prazo de validade. Se a peça mais antiga da linha está para sumir, a ameaça vai junto, então é preciso concretizá-la antes.
- É possível prever o futuro do adversário: se a peça mais antiga dele vai sumir na próxima jogada, sabe-se exatamente que casa vai abrir e que ameaça vai cair. Isso dá a sensação de jogar xadrez em miniatura.
- Jogar numa casa "só para ocupar" fica barato, porque a peça dura pouco.

### Decisões de regra a tomar (e sugestão)

1. **A peça antiga some antes ou depois de checar a vitória?** Sugestão: coloca a peça nova, remove a antiga, depois verifica a vitória. Assim a regra é previsível e o jogador sabe que não pode contar com uma peça prestes a sumir.
2. **A casa liberada pode ser usada pelo adversário no mesmo turno?** Não. Ela só fica livre quando o turno dele começar, o que dá uma ordem clara de eventos.
3. **E se os dois ficarem em loop infinito?** Jogadores perfeitos podem se neutralizar indefinidamente. Definir um limite (por exemplo, 30 turnos por jogador) e, ao atingi-lo, entrar em morte súbita ou declarar empate. Na prática, jogadores humanos raramente chegam lá, mas a regra evita partidas intermináveis.

### Como o jogador enxerga isso

A peça mais velha de cada jogador fica visualmente marcada (esmaecida, com contorno tracejado ou um pequeno contador). Sem esse aviso, o jogador perde peças sem entender por quê, e a mecânica parece injusta em vez de estratégica. As peças podem ter também um indicador de "idade" (1, 2, 3), para ficar totalmente claro.

---

## 2. Cartas de poder

### Como o jogador as recebe

Antes da partida começar, existe uma fase rápida de escolha. Cada jogador vê 4 cartas sorteadas do baralho e escolhe 2 para levar. As escolhas são simultâneas e secretas. Isso já cria um mini-jogo: o que o oponente vai levar? Se eu levar Remover, ele levará Escudo?

### Regras de uso

- Usar uma carta consome o turno inteiro (exceto a Jogada dupla). Esse é o custo principal e o que impede o abuso: usar poder é sempre abrir mão de posicionar uma peça.
- Cada carta só pode ser usada uma vez.
- Só uma carta por turno.
- As cartas só ficam disponíveis depois que cada jogador tiver colocado ao menos 2 peças. Assim a abertura não vira uma sequência de poderes sem tabuleiro.
- Quando uma carta é usada, ela é revelada para os dois, então ambos sabem o que já foi gasto.

### Informação oculta

Cada jogador vê as próprias cartas, e o adversário só vê quantas cartas restam na mão, não quais. Isso abre espaço para blefe: se ele ainda tem uma carta guardada e você não sabe qual é, toda jogada dele passa a ser suspeita.

### Detalhe de cada carta

| Carta | O que faz exatamente | Regras e limites |
|---|---|---|
| **Remover** | Apaga uma peça do adversário no tabuleiro | Não funciona em peça com Escudo. A casa fica livre imediatamente, e o adversário tem uma peça a menos na fila (o que o ajuda a não ser forçado a perder outra por idade tão cedo, algo a considerar no balanceamento) |
| **Bloqueio** | Escolhe uma casa vazia; o adversário não pode jogar nela no próximo turno | Dura só 1 turno. Ideal para impedir uma vitória iminente, e a casa fica marcada com cadeado |
| **Escudo** | Protege uma das suas peças de Remover e Troca por 3 turnos | Não impede que a peça suma por idade. Isso mantém a regra base intacta e dá peso à decisão de qual peça proteger |
| **Troca** | Troca de lugar uma peça sua com uma do adversário | Cada peça mantém sua idade original. Se a troca formar linha para alguém, ela é contada normalmente |
| **Jogada dupla** | Coloca duas peças seguidas no mesmo turno | É a única carta que não gasta o turno, por isso é a mais forte. Sugestão: o desaparecimento por idade acontece após cada colocação, e a vitória é checada após cada uma |

### Caso especial da Troca

Se, depois de trocar, surgir uma linha de 3 para o adversário, quem ganha? Sugestão: o resultado vale como ficou, e vence quem formou a linha, mesmo que seja o adversário. É um risco real de quem usa a carta, e isso é bom, porque cria jogadas ousadas e momentos de "ele fez isso mesmo?".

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

- O timer só começa depois que as animações da jogada anterior terminam, senão o jogador perde tempo vendo a peça sumir.
- Os dois jogadores veem o relógio do outro, para saber quando o adversário está pressionado.
- Nos últimos 3 segundos há aviso visual e sonoro.
- Se alguém desconecta, o relógio dele continua correndo por um tempo (30 a 60 segundos) para dar chance de reconexão. Passou disso, perde por abandono. Sem essa regra, uma queda de internet vira uma forma de fugir de uma derrota.
- Usar carta e pensar em usar carta também gastam tempo, então a pressão do relógio pesa mais nas decisões complexas.

---

## Como as três juntas formam uma partida

1. **Sala e escolha:** os dois entram na sala e fazem a escolha secreta das 2 cartas.
2. **Quem começa:** sorteio na primeira partida. Nas seguintes, quem perdeu começa, para compensar a vantagem de quem joga primeiro.
3. **Fase de abertura (turnos 1 a 6):** cada um coloca 3 peças. Cartas bloqueadas, sem desaparecimento ainda. O foco é posicionamento e leitura do adversário.
4. **Fase de meio de jogo:** o tabuleiro começa a girar, com peças sumindo, cartas entrando em cena e o relógio apertando. É o coração do jogo.
5. **Final:** vitória por linha de 3, por abandono ou por esgotamento de tempo. Em seguida, tela de resultado com revanche em um clique.

### Exemplo de momento "uau"

O jogador tem peças nos cantos 1 e 3, e a casa 2 completaria a linha. O adversário bloqueia a casa 2 jogando nela. A peça mais antiga do jogador está prestes a sumir, então a ameaça vai acabar. Ele usa a carta Troca, trocando a sua peça no centro com a do adversário na casa 2. Agora a linha 1-2-3 é dele, e ele vence antes que ela caia. Esse tipo de virada, que não existe no jogo clássico, é o que torna a partida memorável.

---

## Decisões em aberto

Três escolhas que mexem em todo o restante das regras:

1. **Formato do timer:** fixo, banco de tempo ou híbrido.
2. **Escolha das cartas:** secreta e simultânea, ou sorteada sem escolha.
3. **Limite de turnos:** morte súbita ou empate quando a partida passar do limite.
