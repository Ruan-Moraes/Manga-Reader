# Regressão visual do render

Duas camadas, ambas com expectativas **por fala**:

| Teste | Onde roda | O que confere |
|---|---|---|
| `VisualRegressionTest` | sempre (cenas geradas no teste) | uma cena por regra: piso de fonte em balão liso, coluna vertical japonesa, balão oval, fala sobre arte com dica (inpainting), SFX sobre arte (original intacto), balão com retícula, tradução igual ao original, tradução que não cabe |
| `RealPageRegressionTest` | Ubunchu!: só onde as amostras existem; corpus: sempre | páginas reais de Ubunchu! (ja 01_03, 01_04, 01_07, 01_09, 02_06; en ch02 p.03–04) e as 50 páginas do corpus de validação (`visual-regression/corpus/`) |
| `CorpusOcrReplayTest` | sempre | estágio de OCR das 50 páginas do corpus: resposta do Vision e detector congelados → `OcrAssembly` (o mesmo do worker) → regiões iguais à linha de base |

Asserções (`RegionChecks`): `overflow` esperado; fonte ≥ piso; **tinta original que sobra** ao lado do texto
novo (pixels que eram tinta, continuam tinta e ficam fora da caixa do texto novo, com folga de 3 px); **pixels
alterados fora** dos balões (+15%) e das caixas de texto (+14 px); original idêntico quando deve ser preservado.

## Páginas reais

As imagens (CC BY-NC-SA 2.1 JP, Hiroshi Seo; e a edição em inglês) **não** vão para o repositório. Os fixtures em
`src/test/resources/visual-regression/*.json` guardam só as entradas do render — texto do OCR, tradução congelada
(saída do Google na captura), polígonos, balões e classe do detector por fala — e as expectativas. O teste procura
as páginas em `TOONLIRA_SAMPLES` (padrão `~/Documentos/Projetos/toonlira-samples`) e é pulado sem elas. O LaMa é
trocado por um preenchimento branco determinístico (o modelo não faz parte da regressão).

Nas páginas reais a "tinta que sobra" inclui bordas de balão e arte dentro da caixa de cada fala, então os
valores são uma **linha de base** ("não piorar"): fonte ≥ 85% da gravada, tinta ≤ gravada × 1,1 + 20 px, pixels
fora ≤ gravado + 50.

### Captura histórica de páginas avulsas

As duas ferramentas em `.local/bench/` pertencem à bancada original e não são
distribuídas no repositório. A captura versionada é a do corpus, abaixo.

1. Processar a página no gateway local (`.local/bench/submit_pages.py`) para obter o manifesto de render.
2. `java -cp <classes>:<deps> .local/bench/CaptureFixture.java <detector.onnx> <amostras> <imagem relativa> <manifest.json> src/test/resources/visual-regression/<nome>.json`
   (balões e classes vêm do detector, com a mesma regra do `LayoutInterpreter`).
3. Gravar as expectativas a partir de `api/`: `UPDATE_VISUAL_FIXTURES=1 ./mvnw -pl apps/translation-gateway test -Dtest=RealPageRegressionTest`.

### Mudança intencional de comportamento
Rodar com `UPDATE_VISUAL_FIXTURES=1`, **revisar o diff dos JSON** (quais falas mudaram de fonte/overflow/tinta) e
commitar junto com a mudança — o diff é o registro do que a regra nova alterou.

## Portão de regressão do corpus

O [corpus de validação](../../../../../web/apps/gateway-tester/corpus/README.md)
é a base de regressão para mudanças em OCR, agrupamento e render. O manifesto
do corpus registra a procedência e as condições de cada obra.

- `src/test/resources/corpus-replay/<capítulo>/<página>.vision.pb` — resposta do Cloud Vision, capturada **uma vez**;
- `<página>.detections.json` — saída do detector de balões (ou `{"failed": ...}` quando o detector falhou, como o
  worker trata: agrupamento por proximidade);
- `<página>.regions.json` — linha de base das regiões (texto + caixa) produzidas pelo `OcrAssembly`;
- `visual-regression/corpus/<capítulo>-<página>.json` — fixture de render (falas e tradução congeladas de um lote).

Capturar ou completar: `scripts/regression/capture-corpus.sh [web/apps/gateway-tester/corpus/runs/<lote>]` (pago:
uma chamada de Vision por página ainda sem `.vision.pb`; o detector roda local). Limite: a releitura paga
(`OcrRereadService`) não é reproduzida, então o texto de algumas regiões difere do que o worker publicou.

Uma correção que muda regiões ou o render de propósito regrava as linhas de base com `UPDATE_VISUAL_FIXTURES=1` e
o diff entra no commit. Uma mudança no OCR que altera as falas de uma página invalida a tradução congelada da sua
fixture de render: rodar um lote novo e recapturar essa fixture. O lote pago (botão "Rodar pipeline" do
gateway-tester) continua sendo o portão final; o leitor `#/resultados` compara cada página com o **lote anterior**.

## Galeria local do corpus

A partir de `api/`, exporte as imagens para uma pasta nova. O teste usa traduções gravadas e preenchimento determinístico. Não chama provedores. Deixe `UPDATE_VISUAL_FIXTURES` desativado para preservar as expectativas.

```sh
mkdir -p ../.local/bench
gallery="$(mktemp -d "$PWD/../.local/bench/visual.XXXXXX")"
DUMP_VISUAL="$gallery" ./mvnw -pl apps/translation-gateway test -Dtest=RealPageRegressionTest &&
  python3 apps/translation-gateway/scripts/regression/gallery.py "$gallery"
echo "$gallery/index.html"
```

Abra o HTML local para comparar original e tradução e filtrar os avisos. Mantenha a pasta no lugar porque as imagens originais são referenciadas por caminho relativo. O arquivo `metrics.json` consolida as regiões totais, avaliadas, ausentes e pequenas por página do corpus versionado. A galeria exige todas as páginas desse conjunto, mesmo que o JUnit tenha pulado uma por falta de arquivo. As amostras externas de `TOONLIRA_SAMPLES` não entram na galeria.

## Diagnóstico dos 16 trechos ausentes em 19/12/2026

Reprodução local em macOS, Java 25, com a [galeria do corpus](#galeria-local-do-corpus).
Execute a receita em diretórios distintos antes e depois da mudança. Compare as imagens
e as métricas por página. O teste usa OCR, tradução e detecções congelados e um
preenchimento determinístico no lugar do LaMa. Nenhuma chamada a provedores é necessária.

O índice abaixo começa em zero, na ordem de `regions` do JSON de regressão.
Para separar as causas, confira no depurador de `PageRasterPainter` a decisão de
preservação, a proteção contra sobreposição (`swallowed`), a área retornada por
`mask.fit`, o plano de composição e a restauração por tinta residual. Os 16 casos
chegaram à pintura sem plano. Nenhum foi revertido por tinta residual.

| Página do corpus | Região | Diagnóstico e resultado |
|---|---:|---|
| golden-age-pd-en / jungle_comics_73_page_34 | 0 | Legenda com contorno irregular e arte no retângulo. Máscara sem área útil, reconstrução sem espaço suficiente. |
| pepper-carrot-en-ep06 / p01 | 7 | Efeito inclinado sobre fundo colorido. A máscara isolou 0% da tinta. |
| pepper-carrot-ja-ep06 / p01 | 7 | Efeito inclinado na mesma cena. Só 17% da tinta isolada. |
| pepper-carrot-ko-ep11 / p01 | 6 | Nota horizontal baixa. Recuperada em duas linhas a 12 px usando a margem de papel. |
| pepper-carrot-zh-ep19 / p01 | 9 | As pontas do balão impediam crescer em altura. Recuperada a 12 px a partir das colunas centrais. A pontuação inicial já consta da tradução gravada. |
| ubunchu-ja-ch01 / p01 | 5 | Logotipo desenhado. Sem tinta isolada. |
| ubunchu-ja-ch01 / p01 | 13 | Rótulo curto expandido na tradução. Recuperado em duas linhas a 11 px. |
| ubunchu-ja-ch01 / p01 | 14 | Créditos e endereço sobre ilustração. Máscara sem retângulo útil. |
| ubunchu-ja-ch01 / p03 | 15 | Identificação de personagem sobre desenho. Sem tinta isolada. |
| ubunchu-ja-ch01 / p04 | 1 | Efeito desenhado sobre linhas. Sem tinta isolada. |
| ubunchu-ja-ch01 / p04 | 13 | Efeito repetido junto à moldura. Só 8% da tinta isolada. |
| ubunchu-ja-ch01 / p04 | 19 | Tradução de 83 caracteres para quatro caracteres de origem em efeito desenhado. Restam 36 × 102 px úteis. Exige revisão linguística. |
| ubunchu-ja-ch01 / p06 | 4 | Coluna estreita junto à borda curva. Recuperada a 10 px usando a faixa central. |
| ubunchu-ja-ch01 / p06 | 8 | Texto misto contorna um rosto. Sem tinta isolada. |
| ubunchu-ja-ch01 / p06 | 12 | Cabeçalho desenhado junto à moldura. Sem tinta isolada. |
| ubunchu-ja-ch01 / p06 | 15 | OCR reuniu elementos de tela de vários quadros. Reconstruir a caixa apagaria outras regiões. |

A tentativa final considera a altura real das letras e mantém a distância entre linhas.
Só entra após falharem os planos anteriores e exige pelo menos 90% da tinta isolada,
o mesmo critério da composição comum de letras desenhadas. Mantém os pisos de fonte,
a máscara, as reservas de regiões vizinhas e a verificação de resíduos. A comparação
visual deve incluir bordas, acentos, pontuação e trechos vizinhos. A métrica de tinta
residual também inclui traços da arte, como a borda do balão na p06.

Nas mesmas 50 páginas, 494 regiões e 387 traduções avaliadas, as ausências passaram
de 16 para 12 e as páginas com aviso de 11 para 10. Permaneceram sete fontes pequenas.
Só quatro imagens mudaram. Os 12 casos restantes mantêm o original e continuam
contados como ausências. Para investigá-los, separar efeitos sonoros de falas e
segmentar as áreas sobre arte antes de tentar nova composição.

## Segmentação de oito regiões sobre arte em 20/12/2026

A rodada parte das 12 ausências de 19/12. Reproduza com a [galeria local](#galeria-local-do-corpus)
antes e depois da mudança, em diretórios separados, no macOS com Java 25. Compare
as imagens descomprimidas, as regiões por índice e os totais de `metrics.json`.
A avaliação usa os dados congelados das mesmas 50 páginas e preenchimento determinístico.
A nova segmentação roda no compositor Java e não solicita OCR, tradução ou inpainting.

A máscara original procurava tinta cercada por uma única superfície de cor uniforme.
Em papel aquarelado e letras com contorno branco, os espaços entre traços podem ter
cor diferente do entorno da caixa. Quando a composição comum preservaria o original,
`IsolatedLettering` testa componentes escuros conectados em oito direções. Exige
núcleos pretos, fundo claro predominante e ao menos dois componentes significativos.
Valida tamanho e contenção de cada traço antes de apagar qualquer pixel. Usa a
mediana da cor entre as letras, preserva a inclinação do OCR e rejeita a troca se
o texto não couber ou se outra região ocupar a margem. As regiões marcadas para
preservação deliberada continuam fora dessa tentativa.

| Página e índice a partir de zero | Resultado observado |
|---|---|
| Pepper & Carrot EN 06/01, 7 | Efeito inclinado recuperado em 17 px. |
| Pepper & Carrot JA 06/01, 7 | Efeito inclinado recuperado em 14 px na mesma cena. |
| Ubunchu! 01/03, 15 | Rótulo em duas linhas a 14 px. Amostrar fora do contorno deixava sobras brancas sobre cinza. A amostragem interna preservou o fundo branco. |
| Ubunchu! 01/01, 5 | Logotipo colorido com sobreposição de créditos e ilustração. |
| Ubunchu! 01/04, 1 | Efeito encostado em outra região de OCR e atravessado por linhas do desenho. |
| Ubunchu! 01/04, 13 | Efeito repetido sobre arte e moldura. A tradução gravada também exige revisão linguística. |
| Ubunchu! 01/06, 8 | Polígono inclui elementos de um rosto e traços conectados à ilustração. |
| Ubunchu! 01/06, 12 | Cabeçalho com letras unidas à moldura. |

Os últimos cinco originais continuam intactos e contabilizados como ausentes.
Exigem separar contornos compartilhados ou rever a segmentação do OCR. Uma máscara
retangular apagaria arte. O resultado não comprova a qualidade linguística nem a
reconstrução por um modelo externo.

Nas 387 traduções avaliadas, as ausências caíram de 12 para 9, as páginas com
aviso de 10 para 8 e as fontes pequenas ficaram em 7. Apenas três páginas mudaram.
A maior distância de um centro de pixel alterado ao polígono foi 3,31 px, na
margem de limpeza. Nenhum pixel de outra região OCR foi alterado. A revisão
deve conferir os acentos, a inclinação, o contorno branco e as bordas próximas.

## Legendas com recorte no canto inferior direito em 20/12/2026

Em impressos antigos, o polígono retangular do OCR pode incluir uma parte
do desenho onde a segunda linha da legenda é mais curta. Letras encostadas
na borda também ficam fora da máscara convencional. Na página 34 de Jungle
Comics 73, a área útil estimada pelo compositor ficou pequena demais para
a tradução em português.

Quando as tentativas comuns falham, `SteppedCaption` procura uma legenda
larga, quase horizontal, isolada de outros textos e delimitada pelo detector.
Exige traços de moldura nos quatro lados, duas linhas perpendiculares no
recorte e duas faixas de tinta sobre papel claro. Rejeita diferenças fortes
de cor e traços horizontais longos no interior. O compositor verifica o encaixe
na largura comum às faixas antes de limpar. Só modifica pixels do polígono,
preserva o canto e mantém o grão claro entre letras. A heurística não cobre
recortes em outras orientações, bordas curvas ou desenhos monocromáticos
indistinguíveis das letras. Não usa modelos ou chamadas externas.

Na regressão local, apenas a região 0 dessa página mudou. A tradução coube
em três linhas de 8 px. A expectativa passa de ausência para fonte 8 com
63 pixels escuros coincidentes, métrica que inclui o canto preservado.
Dos 1.441 pixels alterados, todos estão no polígono da legenda e nenhum
está no canto protegido ou em outro polígono. As outras 49 imagens
permaneceram iguais. Nas 387 traduções, as ausências passaram de 9 para 8
e as páginas com aviso de 8 para 7. Permaneceram sete fontes pequenas.
A amostra real positiva ainda é de uma única obra. Os testes sintéticos
cobrem a preservação da moldura e do canto, a falta da borda superior,
uma ilustração colorida e outro texto na margem.

### Pendências na bancada semântica

As oito ausências atuais pertencem a Ubunchu!, capítulo 1. Para repetir,
use o [roteamento híbrido](inpainting.md#roteamento-híbrido-na-bancada) com
os índices abaixo, contando a partir de zero. Nenhuma prévia substitui o
render normal.

| Página e região | Observação |
| --- | --- |
| 1, 5 | A máscara parcial do logotipo colorido foi rejeitada. |
| 1, 14 | Os créditos cabem na prova, mas a reconstrução suaviza os contornos do desenho. |
| 4, 1 | A onomatopeia cabe. Verificar o encontro com as linhas e o efeito vizinho. |
| 4, 13 | A faixa longa foi rejeitada. O sentido do efeito sonoro também requer revisão. |
| 4, 19 | A máscara separa o texto. A tradução gravada contém várias alternativas e não cabe. |
| 6, 8 | A máscara tem blocos distintos próximos ao cabelo. Separar as regiões de OCR. |
| 6, 12 | A prova preserva a moldura. Validar no original o nome lido pelo OCR. |
| 6, 15 | A caixa une duas vinhetas e envolve outros balões. Separar por quadrinho antes de compor. |

## Segmentação de inscrições misturadas em 20/12/2026

O replay das 50 respostas gravadas isolou dois problemas independentes.
O agrupamento por proximidade em idiomas sem espaços concatenava rótulos
latinos de linhas vizinhas. Em uma das linhas, o próprio Vision já havia
atribuído uma palavra a letras situadas em lados opostos de uma divisória.

- `VisionLineGaps` procura uma separação horizontal dentro de uma palavra
  de uma linha, com pelo menos dois símbolos de cada lado. Exige lacuna
  maior que 1,25 vezes a altura conjunta dos dois símbolos, sobreposição
  vertical de pelo menos metade dessa altura, polígonos válidos e partes
  disjuntas. A divisão conserva o texto, a confiança da palavra e os
  separadores finais. Sem espaço para a região adicional, preserva a leitura.
- `OcrRegionGrouper` evita colar rótulos horizontais latinos em linhas vizinhas
  fora de balões nos idiomas com junção sem espaços. Repetições e caixas
  sobrepostas em pelo menos metade da menor área mantêm a regra anterior.
  Com detector disponível, uma inscrição de escrita mista sem espaços pode
  ser dividida entre palavras CJK claramente externas aos balões se a
  lacuna na mesma linha atingir 80% da altura da maior palavra adjacente.
  A distância usa pixels da página, independentemente da proporção.

Reprodução local a partir de `api/`, sem `UPDATE_VISUAL_FIXTURES` e sem provedores.

```sh
./mvnw -o -pl apps/translation-gateway test -Dtest=VisionResponseMapperTest,OcrRegionGrouperTest,CorpusOcrReplayTest
```

### Resultado e limites do replay

Só mudou `corpus-replay/ubunchu-ja-ch01/p06.regions.json`. A página passou
de 27 para 34 regiões. Os índices abaixo são os anteriores e começam em zero.
O texto das partes na ordem original recompõe a leitura anterior após
desconsiderar os espaços e quebras nas extremidades.

| Índice | Partes | Redução da soma das áreas | Conferência |
| --- | ---: | ---: | --- |
| 8 | 4 | 44,2% | Separou os comandos e a inscrição ao lado do rosto. |
| 15 | 5 | 70,6% | Separou a linha na divisória. Nenhuma das três caixas vizinhas antes totalmente cobertas permanece contida. |

As áreas usam as coordenadas arredondadas do replay. Uma das novas caixas
ainda intercepta cerca de 3% de uma vizinha. Com o detector desligado,
a linha na divisória também se separa, mas a inscrição mista mantém o texto
da primeira linha junto. As demais 49 páginas permaneceram iguais nos dois
modos, comparando cada modo com seu resultado anterior.

As letras compartilhadas ou mal lidas não são inferidas pela geometria.
Revisar as grafias, os fragmentos isolados e o encaixe das novas traduções.
A fixture de render de p06 continua com a segmentação e as traduções
anteriores para comparação histórica. A medição de oito ausências continua
sendo a do lote anterior. A nova segmentação precisa de uma nova tradução
e composição da página antes de atualizar essa contagem. A releitura
paga opcional não faz parte do replay.

## Títulos apoiados na divisória em 21/12/2026

Quando o pipeline já tem a página decodificada, a leitura de parágrafos
do Vision pode conferir os pixels do primeiro símbolo de uma linha.
`VisionFrameEdge` exige confiança conhecida abaixo de 70% nesse símbolo
e média de pelo menos 85% nos restantes da palavra. A confiança sozinha
não altera o texto. A caixa precisa conter dois ramos no topo, um intervalo
branco antes da haste fina e uma linha horizontal contínua que se prolonga
para os dois lados. Uma letra bifurcada contínua, uma barra transversal ou
a falta de imagem mantêm o resultado original. A verificação reutiliza a
resposta do provedor sem pedir releitura.

Em p06, índice 13 após a segmentação, a lateral da revista foi lida como a
primeira letra, com confiança de 64%. A exclusão desse símbolo moveu o
início da caixa de 403 para 423 px. O identificador e a ordem da região
permanecem iguais. O replay verifica a nova caixa e o texto reconstruído a
partir dos símbolos. As respostas brutas do Vision permanecem inalteradas.

No render, `FramedHeading` trata o caso em que a limpeza normal recusou
um título horizontal isolado em papel branco. Rastreia os cantos ligados
ao topo e exclui a divisória da máscara, mesmo quando as letras a tocam.
A margem lateral respeita a distância reservada para regiões vizinhas.
Somente depois de verificar o encaixe da tradução o compositor limpa a
área. Fundos coloridos, linhas interrompidas e cantos que avançam sobre o
centro do título ficam fora dessa regra.

A prova local com a página segmentada usa traduções de teste em português.
O título coube em 18 px na versão curta e em 13 px na longa. O manifesto
dessa página registrou 22 regiões de texto, nenhuma ausência e duas fontes
pequenas. Isso mede o encaixe das traduções disponíveis. A comparação
histórica das 50 páginas continua usando as traduções e caixas congeladas.

## Texto livre e efeitos repetidos em 21/12/2026

Há três verificações independentes na página 4 de Ubunchu! em japonês.

- Na região 1, a caixa inclinada se aproxima da inscrição seguinte. Para
  rótulos curtos em hiragana sem encaixe legível, `FreeLettering` busca
  componentes de tinta espessa em papel claro. Uma vizinhança de 3 × 3
  preenchida distingue o centro do pincel das linhas finas. A máscara de
  limpeza e a caixa da nova inscrição precisam respeitar os polígonos
  vizinhos e as áreas já reservadas. O contorno branco pode avançar até
  cinco pixels sobre o cinza uniforme. O resultado usa 32 px. O teste
  visual ainda mede 270 pixels escuros fora das novas letras porque a
  caixa inclui traços do quadro. O teste de preservação verifica a linha
  escura e o efeito vizinho separadamente.
- Na região 13, `CaptionFilter` conserva uma faixa de katakana como efeito
  desenhado. A regra exige texto livre fora de balões, largura de pelo
  menos cinco vezes a altura e quatro repetições completas de uma unidade
  de dois ou três caracteres. Tolera um caractere final excedente do OCR.
  O estado `kept` exclui a região do contador de ausências. O leitor
  continua vendo o desenho japonês.
- Na região 19, o provedor devolveu uma lista de acepções. Antes da revisão,
  `JapaneseGlosses` seleciona a primeira para uma palavra de kana duplicada
  em texto livre de ja para pt-BR, quando há de três a cinco alternativas
  curtas separadas por ponto e vírgula. A ordem é a do provedor. A regra
  não avalia o sentido em contexto e não se aplica a balões. O teste
  `FreeLetteringTest` lê a resposta gravada, aplica a seleção e exige o
  encaixe da alternativa com tamanho legível.

O replay de renderização recebe a tradução gravada, sem passar pela
seleção de acepções. Portanto a lista original permanece na fixture e
continua sem caber nesse replay. A prova que passa pela seleção automática
usa a mesma entrada e desenha a primeira alternativa a 20 px. As duas
medições devem permanecer separadas.

## Letras com contorno claro sobre ilustração em 21/12/2026

Na página 1 de Ubunchu! em japonês, o retângulo do episódio intercepta
o logotipo. A limpeza do retângulo apagava parte do desenho. Nos créditos,
a caixa única inclui uma terceira linha com o endereço e traços da arte.
A composição sobre fundo uniforme não conseguia separar esses elementos.

`OutlinedRows` reconhece componentes escuros com contorno claro recorrente
em duas faixas de uma caixa horizontal. Aceita uma terceira faixa quando
o texto original e a tradução terminam com o mesmo endereço HTTP ou HTTPS.
A posição da URL é inferida pela ordem das linhas. O compositor testa os
glifos de cada palavra contra os pixels protegidos antes de limpar as
duas primeiras faixas. A limpeza conserva os traços coloridos e o endereço.

O logotipo exige uma grande região superior com cor saturada recorrente,
sobreposição parcial e nome traduzido repetido como termo inteiro no
subtítulo. Se a composição falhar, a área sobreposta fica fora da
reconstrução retangular. O logotipo só recebe `kept` por essa regra
quando o nome couber no subtítulo. O desenho permanece em japonês.

Na capa, a fonte mínima do episódio passou de 32 para 29 px e a dos
créditos ficou em 13 px. As medições de tinta residual (44 e 3.480 pixels)
incluem a arte preservada e o endereço original. `OutlinedRowsTest`
confere os pixels coloridos, a área do logotipo e a faixa da URL, além
de testar nome parcial, endereço alterado ou omitido e falta de espaço.

### Comparação local das 50 páginas

| Entradas | Regiões | Texto contado | Ausências | Fontes pequenas |
|---|---:|---:|---:|---:|
| Caixas e traduções congeladas antes do ajuste da capa | 494 | 386 | 6 | 7 |
| Mesmas entradas com o ajuste da capa | 494 | 385 | 4 | 7 |
| Seleção de acepção na página 4 e nova segmentação com traduções de teste na página 6 | 501 | 386 | 0 | 7 |

A primeira redução combina uma tradução visível nos créditos e um
logotipo preservado. O contador exclui regiões mantidas como desenho
e textos idênticos à origem. As quatro ausências do teste congelado
são a lista de acepções da página 4 e três regiões da página 6.
A última linha mede o encaixe em uma prova local com entradas diferentes.
As duas caixas resegmentadas viraram nove. As traduções de teste não
substituem as traduções congeladas. A prova não valida uma nova resposta
de provedor nem a qualidade linguística das traduções.

A comparação das 50 páginas usa a mediana da borda para simular a
reconstrução. A execução adicional com LaMa local nas páginas 1, 4 e 6
reproduziu as contagens da prova. A capa dispensou chamadas ao modelo.

## Recomposição de texto pequeno em fundo plano

Comparação com `9fba6cc4` em Linux, Java 25, com as mesmas 50 entradas congeladas,
mediana da borda e expectativas intactas. A prova local com outra segmentação e
outras traduções não entra nesta comparação.

| Execução | Regiões | Texto contado | Ausências | Fontes pequenas |
|---|---:|---:|---:|---:|
| Antes | 494 | 385 | 4 | 7 |
| Depois | 494 | 385 | 4 | 3 |

O ajuste anterior tentava entrelinha compacta quando faltava uma composição.
Uma tradução que já coubesse em corpo pequeno podia perder espaço com as
métricas verticais da fonte ou com uma palavra longa. Agora o pintor também
tenta recompor esses trechos na mesma caixa, até o menor entre o teto da página
e o primeiro tamanho que atende ao critério de 40%. Usa os contornos reais nas
extremidades e mantém a distância compacta entre linhas. Tenta palavras inteiras
antes da hifenização do idioma e só troca o plano por um maior. Uma linha vazia
explícita impede essa recomposição. O teste sintético em `PageRasterPainterTest`
cobre o ganho dentro da moldura e a preservação da linha vazia.

| Página | Índice (base zero) | Antes → depois (px) | Mínimo para sair do aviso (px) | Observação |
|---|---:|---:|---:|---|
| pepper-carrot-ko-ep11-p00 | 0 | 48 → 48 | 64 | Título tratado como fala comum, no teto da política. |
| pepper-carrot-zh-ep19-p01 | 1 | 13 → 14 | 14 | Três linhas com hifenização. |
| ubunchu-ja-ch01-p01 | 8 | 26 → 26 | 27 | Crédito no teto calculado pela mediana da página. |
| ubunchu-ja-ch01-p03 | 20 | 14 → 16 | 16 | Cinco linhas, com uma conjunção isolada. |
| ubunchu-ja-ch01-p05 | 15 | 17 → 20 | 20 | Hifenização e entrelinha compacta. |
| ubunchu-ja-ch01-p06 | 10 | 17 → 19 | 19 | Palavra longa dividida em sílabas. |
| ubunchu-ja-ch01-p06 | 21 | 14 → 18 | 21 | A caixa ampliada de 117 × 50 px ainda limita a composição. |

Os PNGs de 46 páginas ficaram idênticos byte a byte. Nas outras quatro,
a comparação RGB encontrou diferenças apenas nas cinco caixas de composição
anteriores. A inspeção dos recortes mostrou que o ganho de corpo pode trazer
linhas curtas e mais hífens. A contagem não mede o equilíbrio entre linhas.
Continuam ausentes os índices 19 da p04 e 8, 12 e 15 da p06. O replay de OCR
passou nas 50 páginas em ambas as execuções. A comparação não avalia LaMa.

## Linhas de destaque e balões altos

Na segunda rodada, as mesmas 50 entradas congeladas mantiveram 494 regiões,
385 de texto e as quatro ausências nos mesmos índices. As fontes pequenas
passaram de três para zero pelo mesmo critério de 40%. O replay de OCR
passou nas 50 páginas. A prova com traduções de teste continua separada.

| Página | Índice | Rodada anterior → atual (px) | Composição |
|---|---:|---:|---|
| pepper-carrot-ko-ep11-p00 | 0 | 48 → 64 | Título largo em uma linha |
| ubunchu-ja-ch01-p01 | 8 | 26 → 27 | Crédito destacado em uma linha |
| ubunchu-ja-ch01-p06 | 21 | 18 → 21 | Três linhas com uma hifenização |

O pintor só reconsidera a classe de uma linha pequena que já atingiu o
teto da página. Exige uma linha isolada no terço superior, sem balões
detectados na página, com largura de pelo menos quatro alturas e tamanho
estimado da letra original de pelo menos uma altura. Nesse caso usa o
teto normal da política em vez do teto relativo à mediana. Apenas títulos
de pelo menos meia página de largura podem usar o teto de letras desenhadas.
A recomposição precisa continuar em uma linha e na mesma área. A regra é
geométrica e pode confundir uma fala grande com um título se o detector
perder todos os balões. Há poucos exemplos reais dessa classe no corpus.

Em balões altos, se a faixa ampliada ainda deixa a fonte pequena, o pintor
experimenta faixas mais altas com a mesma verificação de fundo, limites
do balão, obstáculos e reservas vizinhas. A recomposição compacta rejeita
linhas consecutivas com hifens inseridos. Sem essa proteção, uma tentativa
na p06 atingia 21 px dividindo uma palavra em quatro partes.

Comparados à rodada anterior, 47 PNGs foram idênticos byte a byte. As
diferenças RGB ficaram nas duas caixas de destaque e no interior do balão
da p06, sem atingir a borda. Contra a base 9fba6cc4, 44 PNGs ficaram
idênticos. Os testes sintéticos em `PageRasterPainterTest` comparam título
e fala na mesma geometria e verificam a borda de um balão oval. A revisão
visual de linhas curtas, como na p03, continua necessária.

## Prova separada das quatro ausências

`RevisedInputsRenderTest` recompõe duas páginas inteiras sem editar as
entradas ou as expectativas de `RealPageRegressionTest`. Para repetir a
comparação em `api/`, com Java 25 e sem `UPDATE_VISUAL_FIXTURES`:

```bash
frozen="$(mktemp -d)"
revised="$(mktemp -d)"
DUMP_VISUAL="$frozen" DUMP_REVISED="$revised" ./mvnw -pl apps/translation-gateway -am test \
  -Dtest=RealPageRegressionTest,CorpusOcrReplayTest,RevisedInputsRenderTest \
  -Dsurefire.failIfNoSpecifiedTests=false &&
  python3 apps/translation-gateway/scripts/regression/gallery.py "$frozen"
echo "$frozen/index.html"
echo "$revised/p04.png e $revised/p06.png"
```

| Entradas | Regiões | Texto contado | Ausências | Fontes pequenas |
|---|---:|---:|---:|---:|
| 50 páginas congeladas | 494 | 385 | 4 | 0 |
| Apenas p04 com seleção de acepção | 26 | 18 | 0 | 0 |
| Apenas p06 com OCR remontado e traduções de teste | 34 | 22 | 0 | 0 |

A galeria e o arquivo de métricas cobrem apenas a primeira linha.
A prova usa o mesmo preenchimento determinístico da galeria. Na p04,
`JapaneseGlosses` recebe a resposta gravada inteira. O teste exige que
só a tradução do índice 19 mude e que ela seja desenhada.

Na p06, o teste lê a resposta binária e as detecções gravadas pelo mesmo
caminho de `CorpusOcrReplayTest`. Usa os polígonos completos, calcula as
classes com `LayoutInterpreter` e mantém os balões da página congelada.
Reutiliza traduções por texto de origem único e completa os trechos
alterados com exemplos em português e comandos literais. Verifica que
os índices 8, 9, 13 e 18 recebem letras em vez de apenas desaparecerem
da contagem. O encaixe não valida o sentido da inscrição junto ao rosto,
as grafias do OCR ou uma futura resposta do provedor.

### Prolongamento de vogal em balão vertical

Na primeira execução da prova, o Vision gravado reconheceu apenas `お`
no índice 25 da p06. A imagem mostra também o traço vertical de `ー`
abaixo do kana. A caixa do detector inclui esse traço. A caixa original
do Vision termina antes dele. Com um único caractere, o aviso pedia
37 px e o teto da mediana era 33 px.

`VerticalKanaMark` examina a faixa abaixo de um kana isolado em uma caixa
de fala japonesa exclusiva. Exige um traço escuro estreito, contínuo,
centralizado, de comprimento próximo à altura da letra, com espaços nas
pontas. Rejeita tinta lateral e pontos separados. A verificação reutiliza
a página decodificada, respeita os limites de texto e não pede releitura.
Sem imagem ou sem detecção, continua valendo o texto do provedor.
`OcrAssemblyTextBoxTest` cobre também bordas, traços descontínuos, texto
livre e outro idioma. Uma haste isolada de desenho com as mesmas proporções
ainda pode confundir a regra. Há apenas um exemplo positivo no corpus.

O replay recuperou `おー` sem mover o polígono. A prova passou a reutilizar
a tradução congelada “Oh!” e exige pelo menos 33 px e zero avisos. O corpo
não aumentou. A estimativa de tamanho passou a usar os dois caracteres
visíveis. Só a expectativa de texto desse índice mudou no replay das
50 páginas. As entradas de renderização congeladas continuam intactas.

Na inscrição junto ao rosto, o Vision devolveu `あらう` com confiança
inferior a 46% nos dois últimos símbolos. A imagem sugere uma hesitação
repetida. A prova substitui “Vamos lavar” por “Ah, ah!” como hipótese
de encaixe. A leitura, a extensão da caixa e a tradução ainda precisam
de revisão. Não há substituição dessa inscrição no código de produção.

Na inspeção do PNG alternativo, a segunda parte da inscrição japonesa
ainda aparece sob “Ah, ah!” junto ao rosto. O contador de ausências
confirma que o texto traduzido foi composto, mas não mede essa sobra.
Ampliar a limpeza sem segmentar os traços pode atingir o cabelo.
A comparação RGB com a prova anterior mudou apenas o trecho da p06
entre (781, 111) e (835, 137), com o limite final exclusivo. A p04
ficou idêntica, assim como os 50 PNGs e as métricas da galeria congelada.

### Segunda linha junto ao contorno da ilustração

Na prova alternativa da p06, a segunda linha encosta no cabelo mesmo
considerando apenas os pixels mais escuros. O componente conectado inclui
o contorno do desenho. A primeira limpeza de `OverlappingLettering`
preservava esse componente inteiro.

Depois de confirmar o encaixe da tradução, o pintor pode procurar uma
repetição deslocada sob uma inscrição curta em hiragana sobre papel branco.
`RepeatedLettering` acompanha a borda esquerda do traço descendente, reserva
sua espessura com uma margem e exige dois corpos separados à direita.
Compara a tinta do primeiro glifo das duas linhas por sobreposição após
deslocamento horizontal (coeficiente de Dice de pelo menos 0,60). Somente
depois apaga os núcleos da segunda linha e uma franja de um pixel. Uma
região ou composição vizinha na janela ampliada impede a limpeza adicional.

Em relação a `115e7a49`, a única diferença RGB da prova ficou no retângulo
[805, 843) × [139, 170) da p06. Na área de conferência [815, 844) × [139, 171),
os pixels abaixo de 128 em escala de cinza passaram de 236 para zero.
`OverlappingLetteringTest` verifica a tinta residual, pontos do contorno
no contato com a letra, os sinais abaixo, a reserva de outra região e
a recusa com contorno interrompido ou sem o segundo corpo. A p04 alternativa
e os 50 PNGs congelados permaneceram idênticos. As contagens não mudaram.

Há apenas uma ocorrência positiva confirmada no corpus. Um desenho que se
pareça com o glifo e satisfaça as condições geométricas ainda pode causar
um falso positivo. Os dois sinais mais abaixo, fora da leitura confirmada,
permanecem visíveis. A limpeza não confirma o sentido de “Ah, ah!”.

### Conferência de sinais fora da leitura

Abaixo da segunda linha da p06 há dois arcos de tamanho decrescente.
A posição sugere uma continuação da reação, mas também é compatível com
um recurso gráfico de expressão. A caixa ampla do detector inclui
outras inscrições e parte da ilustração. Ela cobre só 55,6% e 55,0%
da tinta dos dois arcos, respectivamente. Nenhum dos dois intercepta
as caixas do replay de OCR. Na prova alternativa, os 117 e 40 pixels
escuros permaneceram com os mesmos níveis de cinza do original.
A decisão foi preservar ambos.

Para comparar outro par, escolha um ponto de tinta de cada componente no
original. Execute em `api/apps/translation-gateway` com NumPy, Pillow e
OpenCV para Python. A opção `--rendered` é facultativa e recebe o PNG da
mesma página, nas dimensões originais. Neste exemplo, `revised` é o
diretório absoluto da prova de entradas revisadas.

```bash
review="$(mktemp -d)"
python3 scripts/regression/paired_marks.py ubunchu-ja-ch01/p06.png 840 175 843 199 \
  --rendered "$revised/p06.png" --output "$review"
python3 -m unittest discover -s scripts/regression -p 'test_*.py'
```

O arquivo `matches.png` mostra até dez recortes por sinal em ordem de
semelhança. `matches.json` registra a cobertura, as comparações individuais
e os pares com deslocamento e escala relativa semelhantes. As caixas usam
x, y, largura e altura em pixels. A busca inclui os próprios exemplos.
O script considera componentes de oito vizinhos abaixo de 128 em escala
de cinza e compara suas máscaras normalizadas para 24 × 24 pelo coeficiente
de Dice. Não tenta reconhecer caracteres, girar formas ou separar tinta
unida a outra linha.

Nas 50 páginas, com Dice mínimo de 0,65, houve 29 e 473 candidatos
individuais, incluindo kana, letras latinas, pontuação e detalhes de arte.
O único par foi a própria referência. A análise de sensibilidade com
`--minimum-dice 0.55` retornou 239 e 1.455 candidatos e o mesmo par único.
Esse parâmetro só afeta a busca local. A falta de outro exemplo não
estabelece a função dos sinais e não autoriza estender a máscara.

### Triagem de linhas, tinta e contornos nas 50 páginas

Com DUMP_VISUAL, RealPageRegressionTest grava também um arquivo
`*.json.audit.json` por página com os limites das linhas desenhadas e os
hífens inseridos pelo compositor. Gere novamente o dump congelado para
obter esses arquivos. No diretório do módulo, com Python 3.10+, Pillow,
NumPy e OpenCV, use o caminho absoluto do dump em `frozen`.

```bash
review="$(mktemp -d)"
python3 scripts/regression/visual_audit.py "$frozen" "$review"
python3 -m unittest discover -s scripts/regression -p 'test_*.py'
```

Abra `index.html` em `review` para comparar original e resultado lado a
lado. O sufixo de cada chave é o índice da região a partir de zero.
O arquivo `audit.json` inclui também os casos sem alerta.

Na comparação com af068ef8, os 50 PNGs e os 50 arquivos de métricas
permaneceram idênticos byte a byte. Das 494 regiões, 385 eram de texto,
com quatro ausências e zero fontes pequenas. A triagem sinalizou 134 das
381 regiões de texto desenhadas. Uma região pode aparecer em várias linhas.

| Indicador | Critério de revisão | Regiões |
| --- | --- | ---: |
| Tinta | Pelo menos 40 pixels escuros quase inalterados no polígono OCR, fora das caixas de linha com folga e dos traços longos | 90 |
| Linha curta | Largura mínima inferior a 30% da máxima | 29 |
| Traço | Pelo menos 8 pixels clareados acima de 200 em retas escuras horizontais ou verticais de pelo menos 61 pixels na vizinhança | 26 |
| Hifenização | Dois ou mais hífens inseridos na região | 0 |

Houve quatro inserções isoladas. Em Ubunchu p03, a região 20 tem uma
linha só com “e”. Nas regiões 0 e 16 há interrupções de bordas. Compare
também o balão da p02, região 10, e a moldura em degrau de Jungle Comics 2,
página 19, região 7. Esses casos ajudam a investigar o que a máscara cobre
antes do preenchimento. O replay usa a mediana da borda e não permite
concluir como o LaMa reconstruiria os mesmos contornos.

Os sinais servem para revisão visual. Arte preservada pode contar como
tinta e um corte vizinho pode aparecer em mais de um recorte. Curvas,
diagonais e resíduos sob o texto novo podem passar despercebidos.
A razão de larguras requer atenção em créditos inclinados ou compostos
por palavra. Mantenha a prova de entradas revisadas fora desta contagem.

### Retas de moldura que atravessam a área de reconstrução

A caixa de OCR pode incluir uma divisória inteira, mesmo quando a tradução
cabe ao lado dela. Antes de chamar o reconstrutor, `FrameLines` guarda as
retas escuras contínuas que atravessam a caixa já ampliada e avançam mais
6 px em cada ponta. Após uma reconstrução bem-sucedida, restitui esses
pixels antes da composição do texto. A máscara enviada ao modelo permanece
igual. A proteção também vale para o preenchimento por mediana do replay.

A busca cobre os 10% externos de cada lado, até 20 px. Exige pelo menos
duas linhas paralelas adjacentes de 80 px contínuos com luminância
abaixo de 110 e fundo claro (acima de 200)
a 6 px dos dois lados em pelo menos 75% do percurso. A extensão reduz a
chance de preservar uma haste contida no OCR. A verificação do fundo
exclui faixas escuras largas. Curvas, linhas inclinadas, molduras em degrau
e linhas sem contexto suficiente nas duas pontas ficam fora dessa regra.

Os arquivos de teste `*.json.frames` contêm retângulos de arte verificados
visualmente, em pixels (x, y, largura, altura). O teste exige igualdade
exata com a imagem original em cada retângulo antes de separar esses pixels
da contagem de resíduos de letras. Os limites de resíduos e as entradas
congeladas não mudaram. Essas anotações não participam da renderização.

Comparando com 5ecfe91f, 48 PNGs ficaram idênticos. Em Ubunchu p02 e p03,
os 664 e 1.732 pixels alterados, respectivamente, voltaram à cor original.
Além das três divisórias anotadas, houve recuperação de uma fileira da
borda acima da legenda na p02. As métricas e as linhas desenhadas ficaram
idênticas nas 50 páginas. Ainda há 26 regiões sinalizadas por perda de
traços. Na p02 região 10 o indicador caiu de 540 para 135 pixels, e na p03
regiões 0 e 16 caiu de 1.458 para 402 e de 883 para 207. A simulação por
mediana ainda corta cabelo e traços inclinados.

### Contornos que cruzam cantos da caixa de limpeza

Uma borda de balão pode entrar por um lado da caixa e sair por outro
adjacente. Para esses casos, `FrameLines` percorre o canto nos dois eixos,
partindo de 6 px fora da caixa. A cada passo, busca uma faixa escura de
2 a 6 px com papel claro dos dois lados. O centro pode se deslocar até
1,5 px por passo, e cada extremidade até 2 px. A busca para se a faixa
desaparecer ou houver mais de uma continuação compatível.

Só há restauração se o caminho avançar pelo menos 16 px para dentro da
caixa no eixo percorrido e atingir pelo menos 4 px fora do lado adjacente.
O pintor copia apenas a tinta original da faixa antes de desenhar a
tradução. O método não prolonga curvas interrompidas nem preenche lacunas.

Na comparação com d3a14a23, mudaram 217 pixels em Ubunchu p03, região
25. Os dois trechos recuperados, com 103 e 114 pixels, correspondem ao
contorno inclinado e à curva inferior direita. Os retângulos estreitos
em `.frames` exigem que cada trecho seja idêntico ao original. A triagem
bruta, que não consulta essas anotações, passou de 90 para 91 alertas de
tinta porque contabilizou 134 pixels dos contornos dentro do polígono.
A revisão do recorte confirmou que a mudança não trouxe letras de volta.
As outras 49 páginas, as métricas e a geometria do texto ficaram idênticas.
Ainda há cortes à esquerda e na parte superior da mesma região. O teste
com mediana não avalia a reconstrução pelo LaMa.

### Divisórias longas em caixas curtas

Para verificar uma reta, a busca começa com o comprimento da caixa de
limpeza mais 6 px em cada ponta. Se essa janela tiver menos de 80 px,
o leitor distribui a diferença entre as duas pontas, com o pixel ímpar
no fim. Exige a reta contínua em toda a janela e aplica a mesma proporção
mínima de papel claro ao percurso completo. Se a janela sair da página,
descarta a candidata. Os pixels adicionais servem apenas para leitura.

O teste sintético compara uma reta de 80 px com outra de 79 px que também
atravessa a caixa. Ele verifica que a segunda continua descartada e que a
restauração da primeira não alcança o contexto adicional.

Em relação a ac8b0033, a única mudança nas 50 páginas foi a recuperação de
268 pixels originais da divisória esquerda em Ubunchu p03 (4 × 67 px).
O trecho recebeu uma verificação de igualdade exata em `.frames`. A janela
anterior tinha 79 px. Os alertas de perda de traço passaram de 26 para 24
porque os recortes das regiões 25 e 4 incluíam a mesma divisória. As
métricas e a geometria do texto permaneceram idênticas. A curva superior
que entra e sai pelo mesmo lado da caixa continua parcialmente apagada.

### Arcos rasos na mesma borda

O pintor examina uma faixa de até 14 px dentro da caixa, com 3 px de
contexto externo. Procura uma curva com dois contatos separados na margem
externa e pelo menos 80 px de extensão. Cada coluna deve ter uma faixa
contínua de tinta ligada à anterior por vizinhança de oito pixels. A
espessura média precisa ficar entre 2 e 5 px. O mesmo exame vale para
linhas, com os eixos trocados.

Uma lacuna no percurso, um ramo que alcança o limite interno ou um
terceiro contato invalidam a candidata. Tinta separada por pelo menos
três pixels claros em profundidade fica fora do percurso. Isso evita
copiar letras próximas. A restauração só escreve pixels originais dentro
da caixa. A regra não reconstrói trechos ausentes no original.

Em relação a 36fc40e3, a comparação por mediana recuperou os 269 pixels
originais do arco superior de Ubunchu p03, região 25. Os retângulos em
`.frames` cobrem o trecho verificado no recorte. Os outros 49 PNGs e os
50 pares de arquivos de métricas e geometria permaneceram idênticos.
O indicador de retas continuou em 24 alertas, pois não mede essa curva.

### Balanço da legibilidade e dos contornos em 633d5184

| Medição | Páginas | Regiões de texto | Ausências | Fontes pequenas |
|---|---:|---:|---:|---:|
| Congelada em 9fba6cc4 | 50 | 385 | 4 | 7 |
| Congelada após as correções | 50 | 385 | 4 | 0 |
| Prova separada com entradas revisadas | 2 | 40 | 0 | 0 |

As quatro mudanças de contorno, comparadas em conjunto com 5ecfe91f,
recuperaram 3.150 pixels com a cor exata do original em Ubunchu p02
(664) e p03 (2.486). Os demais 48 PNGs e os arquivos de métricas e
geometria das 50 páginas permaneceram idênticos. A comparação usa
preenchimento por mediana.

Das 381 regiões de texto desenhadas na medição congelada, 133 receberam
algum alerta de revisão. Há 91 sinais de tinta, 29 de linha curta e 24
de perda de traço, com sobreposição e falsos positivos. As quatro
hifenizações inseridas ocorreram em regiões distintas.

O próximo passo é comparar a [execução com LaMa](inpainting.md#instalação-local)
com a mediana, conferindo os contornos anotados e os resíduos nos recortes.
Depois, revisar as linhas curtas e validar a segmentação da p06 com
traduções reais antes de considerar resolvidas as ausências de ponta a ponta.

### Última linha curta em parágrafos comuns

Quando a tinta da última linha ocupa menos de 30% da largura da penúltima,
o compositor tenta transferir uma palavra inteira para o fim do parágrafo.
Só aceita uma quebra entre espaços permitida pelo segmentador, preserva
a fonte e a quantidade de linhas e exige que a menor das duas novas
larguras alcance 55% da maior. O par não pode ficar mais largo. A regra
não atravessa quebras explícitas e não participa das tentativas com
hifenização, espaçamento compacto ou fonte de letreiro pesado.

Na comparação por mediana com 64e6a327, os alertas de linha curta caíram
de 29 para 24. As cinco mudanças ocorreram em Pepper & Carrot, nas regiões
en ep06 p06 #8, es ep24 p01 #4, ja ep06 p02 #2, zh ep19 p04 #3 e zh ep19
p05 #10. Na primeira, as duas últimas larguras passaram de 211 e 45 px para
157 e 97 px. As demais 45 imagens e os 50 arquivos de métricas ficaram
idênticos. A auditoria registrou 129 regiões para revisão, 91 alertas de
tinta, 24 de traço e quatro hífens isolados. Permanecem casos em linhas
intermediárias e finais sem espaço para outra palavra inteira.

### Linhas intermediárias e redistribuição entre três linhas

A composição comum percorre cada parágrafo de baixo para cima. Se a
redistribuição entre duas linhas falhar, pode mover uma palavra inteira
em cada uma das duas quebras anteriores. A alternativa só é aceita com
as mesmas restrições de largura e equilíbrio aplicadas às três linhas
em conjunto. O teste cobre também uma quebra explícita de parágrafo
que impede o empréstimo da primeira palavra necessária à redistribuição.

Em relação a 4fb26527, apenas a região 1 de Pepper & Carrot ja ep06 p06
mudou. O trecho com “pela” isolado passou de larguras de 113, 124 e 29 px
para 66, 87 e 115 px. A fonte permaneceu em 16 px e a fala em cinco linhas.
As outras 49 imagens e os 50 arquivos de métricas ficaram idênticos.
A triagem passou de 24 para 23 alertas de linha curta, com quatro no
início, três no meio e 16 no fim. Um dos três intermediários é um título
com palavras medidas separadamente na mesma altura. A contagem bruta
inclui esse caso. A validação continua usando a mediana.

### Revisão dos resíduos de tinta por componente

Na galeria de `visual_audit.py`, abra **Ver tinta sinalizada** para comparar
a marcação com o par original e tradução. Os filtros de tinta se sobrepõem.
A classificação usa componentes escuros de oito vizinhos na imagem de
origem, antes de recortar pelo polígono e excluir os limites das linhas
novas. Os pixels sinalizados de cada componente recebem uma única cor.

| Cor | Campo em audit.json | Interpretação | Regiões com a cor | Pixels |
| --- | --- | --- | ---: | ---: |
| Azul | crossing | O componente sai do polígono ou toca a borda da janela | 90 | 20.933 |
| Laranja | partial | Componente interno com apenas parte dos pixels sinalizados | 8 | 405 |
| Rosa | intact | Componente interno com todos os pixels escuros sinalizados | 30 | 3.607 |

Na execução por mediana de 8c531eea, 56 dos 91 alertas têm apenas azul.
A soma das cores reproduz os 24.945 pixels sinalizados nos 91 recortes.
A marcação parcial pode resultar de sobreposição com a tradução. Uma
forma inteira pode ser parte de um desenho, endereço ou crédito.

Na revisão visual, Pepper & Carrot es ep24 p02 #11 manteve a aspa angular
de abertura à esquerda da nova frase, que já contém as aspas. Em Wings
Comics 61 página 4 #1 ficou a inicial estilizada da legenda. Em Ubunchu
p04 #18 há um dos dois grupos de letras manuscritas junto à moldura. O
endereço de Ubunchu p01 #14 e o detalhe do aparelho na p02 #7 mostram o
risco de apagar toda a tinta rosa. O contorno restaurado de Ubunchu p03
#25 aparece em azul. Nenhuma dessas cores autoriza limpeza automática.

O próximo teste de limpeza deve separar pontuação isolada no papel de
balões dos traços de borda e das ilustrações. Compare também com LaMa
quando o modelo estiver disponível. As cores não alteram a renderização,
os limites de alerta ou os recortes lado a lado.

### Aspas junto ao contorno de um balão

Na limpeza plana, a suavização pode unir uma aspa ao contorno mesmo
quando os núcleos escuros estão separados. Antes de desenhar a tradução,
`PairedPunctuation` verifica se uma linha do OCR começa com pontuação de
abertura de citação e inclui uma de fechamento pelas categorias Unicode.
A busca exige papel quase branco e pelo menos 96 px de largura.

A candidata precisa estar intacta dentro do polígono, na faixa esquerda
de 32 px, sem tocar o limite da busca. O componente de oito vizinhos é
definido pela média RGB inferior a 128. Exige pelo menos 20 pixels,
altura de 5 a 20 px e largura entre uma e duas vezes a altura. A máscara
espelhada precisa alcançar Dice de pelo menos 0,90 com tinta original já
removida na mesma altura na faixa direita. A limpeza se restringe à caixa
da marca e preserva a suavização adjacente a outra tinta escura.

Os testes cobrem o par confirmado, a falta de indicação no OCR, contato
direto com o contorno, fechamento ainda presente, formas divergentes e
fundo colorido. A regra não cobre aspas retas ou sinais sem par verificável.

Contra dd675886, a comparação por mediana mudou 77 pixels em uma área
de 13 × 9 px em Pepper & Carrot es ep24 p02 #11. Os 55 pixels do núcleo
da abertura original foram limpos. Nenhum outro núcleo escuro ou pixel
da tradução foi alterado. A suavização fora da caixa pode deixar pontos
claros. Os 49 outros PNGs e os 50 pares de métricas e geometria ficaram
idênticos. Os alertas com componente inteiro passaram de 30 para 29.
Ainda há 91 alertas de tinta porque o recorte inclui o contorno do balão.

### Inicial vazada de legenda impressa

Em digitalizações, a suavização de uma letra grande pode alcançar a
moldura. A limpeza plana conserva então a inicial junto com a borda.
Depois da limpeza e antes da composição, `OutlinedInitial` verifica a
extremidade esquerda de linhas únicas com pelo menos oito maiúsculas,
sem minúsculas, altura de 16 a 64 px e largura mínima de seis alturas.

A busca exige um componente escuro intacto (luminância abaixo de 130,
oito vizinhos) que ocupe pelo menos 75% da altura, com inclinação para
a direita, miolo claro e pelo menos 90% dos pixels no polígono. O espaço
interno precisa estar fechado para percursos de quatro vizinhos e não
pode conter outra forma escura. Duas faixas consecutivas à direita
precisam mostrar que a limpeza já removeu tinta na altura da linha.
A cor de reposição vem do papel claro à direita em cada linha de pixels.
Uma vizinhança de um pixel protege outros traços escuros.

Os testes sintéticos cobrem a inicial com miolo de outra tonalidade,
forma sólida, contato direto com a moldura, letra sem inclinação, falta
de tinta removida ao lado, mistura de maiúsculas e minúsculas, amostra
escura, contorno aberto e desenho interno. Essas verificações geométricas
não reconhecem caracteres e ainda podem confundir um emblema vazado e
inclinado com uma letra. A revisão visual continua necessária.

Na comparação por mediana com 71b1ded2, apenas Wings Comics 61 página 4
#1 mudou. A alteração atingiu 285 pixels em 18 × 23 px, entre eles os
112 pixels do componente original abaixo de 130. Nenhum outro pixel
abaixo desse limiar mudou. Na auditoria, que usa luminância abaixo de
110, a tinta sinalizada caiu de 244 para 157 px. Restaram 115 px ligados
ao exterior e 42 em componentes inteiros. O alerta permanece. As outras
49 imagens e os 50 pares de arquivos de métricas e geometria ficaram
idênticos.

### Repetição manuscrita em duas linhas sobre papel branco

A suavização pode ligar a primeira ocorrência à moldura e deixar apenas a
segunda disponível para a limpeza plana. Antes de desenhar a tradução,
`StackedRepeat` exige duas metades iguais no texto reconhecido, dois
componentes escuros largos empilhados, o superior intacto e o inferior
já limpo. A janela deve estar em escala de cinza e ter maioria de pixels
brancos. O núcleo usa oito vizinhos e cinza abaixo de 128.

A comparação alinha os extremos esquerdo e superior de cada componente,
admite variação de um pixel em cada eixo e exige Dice de pelo menos 0,80.
A referência inferior já apagada pode ultrapassar em um pixel a base
arredondada da caixa. A busca verifica a ocupação das regiões vizinhas
por linha. O preenchimento protege a borda de outros traços escuros.
Os testes incluem formas diferentes, contato com a moldura, região
reservada, imagem colorida, texto sem repetição e ambas as cópias visíveis.

Em relação a df2255fa, a simulação por mediana mudou apenas Ubunchu p04
#18. O par alcançou Dice de 0,842. Os 489 pixels alterados incluem os
366 pixels do núcleo superior e nenhum outro pixel escuro. A triagem
de tinta caiu de 394 para 36 px, todos ligados ao exterior. Os alertas
de tinta passaram de 91 para 90. As 49 outras imagens e os 50 pares de
métricas e geometria ficaram idênticos. O resultado não cobre grupos
com várias letras desconectadas ou papel colorido.

### Revisão de componentes inteiros

Em `audit.json`, cada região desenhada inclui `components`, com os grupos
inteiros de tinta ligados por oito vizinhos. As caixas usam coordenadas
em pixels da página original, a partir do canto superior esquerdo.
A lista segue a área de tinta em ordem decrescente, com desempate por
linha e coluna. A soma de `pixels` reproduz `intact`. Para alertas de
tinta, a galeria amplia o maior componente em 4× com até 24 px de contexto
por lado. Os demais continuam disponíveis na máscara colorida.

Na reanálise das 50 páginas de e642b635 por mediana, os 381 pares e as
90 máscaras ficaram idênticos byte a byte. Foram geradas 28 ampliações.
Em Ubunchu p04 #23, a limpeza removeu o início de インストール e deixou
o restante no rodapé do balão. A palavra não aparece na transcrição da
região. É um caso para revisar cobertura do OCR e tradução antes de
ampliar qualquer máscara. A contagem de ausências mede apenas regiões
de texto já reconhecidas.

### Rodapé parcialmente apagado

A auditoria procura, junto à borda inferior do OCR e abaixo da última
linha traduzida, grupos alinhados com pelo menos duas marcas preservadas
e uma clareada. A comparação usa os componentes escuros do original,
inclusive os que atravessam a borda. Para classificar uma marca, pelo
menos 80% dos pixels devem permanecer iguais (tolerância de 8 níveis)
ou ficar acima de 200 em escala de cinza. O tamanho da fonte define
a escala de busca. O alerta independe do total de tinta residual.

No mesmo lote por mediana de 50 páginas, apenas Ubunchu p04 #23 acionou
o alerta. A inspeção mostrou perda nas duas pontas de インストール.
A região já tinha alerta de tinta, mantendo o total em 127 de 381.
Os 499 arquivos PNG de revisão permaneceram idênticos aos de 7364af2c.
O sinal não reconhece palavras nem autoriza limpeza. Pode incluir arte
e não cobre inscrições totalmente apagadas, encobertas pela tradução
ou situadas em outras bordas.

### Inscrição secundária e cobertura do OCR

Na p04, o texto da captura Vision omite インストール e a detecção
`text-22` cobre a fala e parte da inscrição no mesmo balão. Restaurar as
pontas após limpar a fala devolveu 204 pixels idênticos ao original, mas
elevou a tinta residual para 232 px, acima do limite de 189. A hipótese
foi descartada. A produção e as expectativas congeladas foram mantidas.

Em 89accb21, separar a nota manualmente ainda deixava uma ausência
com “Instalar”. Variar o limite inferior de 1455 a 1466 px não resolveu
o encaixe. A máscara com margem encontrou 77 × 16 px úteis, insuficientes
para a altura de linha normal. Ao partir do retângulo sem margem, o
algoritmo de recorte por bordas descartou todas as linhas junto à curva.

Quando a tentativa compacta falha nesse caso, o renderizador volta à
faixa com margem dentro do balão. Verifica as áreas já reservadas e usa
os limites dos glifos com o maior dos dois mínimos de legibilidade.
A limpeza continua restrita à máscara existente.

Em `RevisedInputsRenderTest`, use `DUMP_REVISED` em diretório existente
para comparar as provas separadas por mediana.

- `p04.png` e `p06.png` mantêm as entradas revisadas anteriores.
- `p04-note.png` acrescenta duas caixas manuais em lugar da fala única,
  com transcrição e tradução de exemplo. “Instalar” cabe a 20 px.
  São 19 regiões de texto, zero ausências e zero fontes pequenas.
  Os 957 pixels alterados em relação à prova da nota em 89accb21 ficam
  na caixa da inscrição. O componente escuro do contorno no recorte
  (385, 1240) de 155 × 230 px manteve seus 2.106 pixels.
- `p04-note-overflow.png` força uma tradução longa demais. A nota
  original fica intacta e a ausência é registrada.

As imagens, métricas e geometrias das 50 entradas congeladas permaneceram
idênticas. A recuperação automática da nota ainda exige uma nova leitura
da faixa omitida pela captura original.

### Recorte de releitura após a renderização

Para cada alerta de rodapé parcialmente apagado, a auditoria exporta
`*.footer.png` diretamente da página original. O campo `footer` em
`audit.json` contém esquerda, topo, direita e base em pixels, com os
dois últimos limites exclusivos, ou `null` quando não há candidato.
A busca percorre a linha inteira e prioriza o grupo alinhado com mais
marcas, depois o mais largo. Preserva dois pixels laterais e um abaixo.
O topo coincide com o primeiro traço para separar a fala anterior.

No lote de 50 páginas de bd60dbc1, o único recorte foi o da p04 #23.
A caixa [416, 1429, 507, 1458] coincidiu com a anotação manual da prova
de encaixe. Os demais campos da auditoria e os 499 PNGs anteriores
permaneceram idênticos. Um exemplo positivo não mede a precisão geral.

A releitura local com Tesseract 5.5.0 em modo de linha única (`--psm 7`,
japonês em tessdata_best e tessdata_fast) não recuperou a palavra.
O recorte inclui parte da curva do balão. Mesmo isolando os componentes
e ampliando a linha, as leituras divergiram da transcrição manual.
O arquivo é para revisão, sem substituir texto nem alterar traduções.
A localização depende da comparação antes/depois e não cobre inscrições
totalmente apagadas ou totalmente preservadas.

### Releitura japonesa local para revisão

O script opcional `scripts/regression/footer_ocr.py` usa EasyOCR 1.7.2
em CPU, sem detecção, quantização ou download automático. Instale EasyOCR
em ambiente separado e extraia
[japanese_g2.pth](https://github.com/JaidedAI/EasyOCR/releases/download/v1.3/japanese_g2.zip)
no diretório de modelos. O script confere o SHA-256 antes de carregar.
Passe apenas recortes japoneses. A saída é uma linha JSON por arquivo.

```bash
python3 scripts/regression/footer_ocr.py "$MODELOS" "$GALERIA"/*.footer.png
```

Além da leitura direta, o experimento isola componentes que não tocam
simultaneamente a base e uma lateral. Mantém inclusive pontos pequenos
por causa dos diacríticos. Acrescenta margem, amplia 3× e compara raios
de afinamento de 0, 1 e 2 pixels. Sem componentes restantes, a lista
fica vazia. `disagreement` indica divergência entre leituras. Nenhuma
opção é aplicada à página.

Na única candidata do lote de 50 páginas, p04 #23, os raios 1 e 2
produziram インストール (0,9443 e 0,9848). A leitura direta e a versão
sem afinamento erraram. A escolha das variantes foi exploratória sobre
esse mesmo exemplo. O modelo é de reconhecimento geral de japonês.

Em controles impressos com Noto Sans CJK JP a 24 px, o raio 1 acertou
カタカナ, ダウンロード e ありがとう. O raio 2 perdeu diacríticos nos
dois últimos, inclusive com pontuação de 0,9965 para タウンロート.
Uma curva isolada nos cantos inferiores não gerou leitura. Essas
pontuações não bastam para aceitar uma transcrição sem revisão.

### Controles japoneses de linha única

Com o mesmo ambiente e os pesos locais da releitura, execute no módulo

```bash
python3 scripts/regression/evaluate_footer.py "$MODELOS" > /tmp/controles-ja.json
```

O arquivo `footer_controls.json` contém transcrições conferidas visualmente
para 24 recortes horizontais de 11 páginas. O avaliador usa as caixas
congeladas para recortar as páginas originais. A nota manuscrita da p04
usada no ajuste não entra na amostra. Os exemplos misturam títulos, falas
e inscrições já localizadas. Medem a leitura de uma linha fornecida ao
modelo, sem avaliar a detecção de omissões. A comparação exige igualdade
após NFKC e remoção de espaços, preservando diferenças de pontuação e
diacríticos. Saída vazia conta como abstenção.

| Regra | Acertos | Erros | Abstenções |
| --- | ---: | ---: | ---: |
| Original | 8 | 16 | 0 |
| Maior pontuação entre quatro leituras | 9 | 15 | 0 |
| Pelo menos três votos | 5 | 4 | 15 |
| Quatro votos | 4 | 1 | 19 |
| Original com margem branca | 10 | 14 | 0 |

As quatro variantes compartilham o modelo. Todas leram ええっ?4 em
lugar de ええっ?!! no mesmo recorte. A margem de 20% da altura em cada
lado foi testada depois de examinar os erros e não participa dos votos.
Ela recuperou quatro leituras e perdeu duas em relação ao original.
Nenhuma das regras autoriza substituição automática. O relatório inclui
as propostas por recorte para revisão. A prova não altera o corpus.

### Segunda leitura com Manga Image Translator

A experiência usa o reconhecedor de 48 px do
[Manga Image Translator](https://github.com/zyddnys/manga-image-translator/tree/d7ede06e605a52a8918929c13ae8b24a719ec3ba),
distinto do Manga OCR de kha-white. O acesso ao Hugging Face para obter
este último foi bloqueado na VM. Para reproduzir, disponibilize a classe
`manga_translator.ocr.model_48px.OCR` no ambiente Python. Na VM foram
isoladas as definições da rede a partir de `ConvNeXtBlock` até o fim
de `OCR`, com os imports da rede e o módulo `xpos_relative_position`,
sem inicializar o restante da aplicação. Foram usados PyTorch em CPU,
einops 0.8.2 e uma thread. Coloque `ocr_ar_48px.ckpt` e
`alphabet-all-v7.txt` da [versão beta-0.3](https://github.com/zyddnys/manga-image-translator/releases/tag/beta-0.3)
em `MODELOS_48`. O avaliador confere os dois SHA-256 antes da carga.

```bash
OMP_NUM_THREADS=1 python3 scripts/regression/evaluate_48px.py "$MODELOS_48" \
  --easy-report /tmp/controles-ja.json \
  --probe "$GALERIA/ubunchu-ja-ch01-p04-23.footer.png" > /tmp/controles-48.json
```

A rede recebe cada recorte em cinza repetido nos três canais, com altura
48 e proporção preservada. As duas execuções produziram as mesmas leituras.
Nos 24 controles, houve 19 acertos e cinco erros. A concordância com a
leitura direta do EasyOCR teve oito acertos, zero erros observados e 16
abstenções. Oito casos são insuficientes para autorizar trocas automáticas.

A prova opcional fica fora da contagem. O modelo acertou インストール
na p06 #7, mas errou as quatro variantes da inscrição manuscrita da p04
#23. A avaliação mede reconhecimento em regiões já localizadas. Nenhuma
saída altera o OCR congelado, a renderização ou a tradução.

### Manuscritos e margem branca no modelo de 48 px

O grupo adicional em `handwriting_controls.json` contém 11 recortes
manuais de linha única das páginas 02, 03 e 06 de Ubunchu, incluindo
fragmentos e comandos em alfabeto latino. As caixas usam coordenadas
da página original com direita e base exclusivas. Foram conferidas
visualmente antes da inferência. Não incluem a nota de desenvolvimento
da p04. Há páginas em comum com os 24 controles, sem repetir recortes.
O teste fornece a localização e não mede a segmentação automática.

```bash
python3 scripts/regression/evaluate_footer.py "$MODELOS" --handwriting > /tmp/manuscritos-ja.json
OMP_NUM_THREADS=1 python3 scripts/regression/evaluate_48px.py "$MODELOS_48" \
  --handwriting --compare-padding --easy-report /tmp/manuscritos-ja.json > /tmp/manuscritos-48.json
```

Para repetir nos 24 controles, retire `--handwriting` dos dois comandos
e grave os resultados em arquivos separados. A comparação usa a mesma
margem branca de 20% da altura em cada lado antes do redimensionamento.
A concordância considera apenas as leituras diretas.

| Grupo | EasyOCR direto | EasyOCR com margem | 48 px direto | 48 px com margem |
| --- | ---: | ---: | ---: | ---: |
| Controles anteriores | 8/24 | 10/24 | 19/24 | 15/24 |
| Linhas manuscritas | 1/11 | 3/11 | 3/11 | 3/11 |

Nos controles anteriores, os cinco erros diretos de 48 px foram a troca
de ワ por ヮ em クワッ?, a leitura parcial de アキバ帰りの, a retenção
apenas do símbolo inicial em ※ウブントゥですよ, a confusão de クルッ
com caracteres latinos e dígito e a duplicação de ッ em コーデック.
A margem recuperou apenas a linha iniciada por ※ e prejudicou outras
cinco, inclusive インストール. Nos manuscritos, recuperou um fragmento
e perdeu シス管. A concordância direta acertou uma linha e se absteve
em dez. Os comandos wget e make tiveram erros no modelo de 48 px nas
duas condições. Não aplicar margem global nem substituir comandos
automaticamente com base nesta prova.

### Inclinação e curvatura em linhas horizontais

Para comparar cada modelo com sua leitura direta nos dois grupos, use
os ambientes descritos acima e execute no módulo

```bash
OMP_NUM_THREADS=1 python3 scripts/regression/evaluate_geometry.py 48px "$MODELOS_48" > /tmp/forma-48.json
OMP_NUM_THREADS=1 python3 scripts/regression/evaluate_geometry.py easyocr "$MODELOS" > /tmp/forma-easy.json
```

O ensaio busca uma projeção horizontal de tinta mais concentrada
com deslocamentos lineares ou quadráticos. Exige ganho de 10% nessa
medida para tentar outra leitura. O deslocamento inteiro de cada coluna
preserva a sequência de pixels não brancos, verificada nos 35 recortes.
O fundo adicional é branco. A pontuação geométrica não mede a precisão
do reconhecimento. As linhas sem mudança reutilizam a leitura direta.

A curva foi aplicada a アキバ帰りの e コーデック, e a inclinação a
んだぞ! e wgetで. Os dois modelos erraram os quatro casos antes e
depois. O modelo de 48 px manteve 19/24 e 3/11 acertos, e o EasyOCR
manteve 8/24 e 1/11. As leituras diretas normalizadas reproduziram
as anteriores nos dois grupos. A nota de desenvolvimento ficou de fora.

Nos quatro recortes, traços vizinhos também se deslocaram e a altura
aumentou. Em アキバ帰りの ela passou de 59 para 83 px. A redução para
a altura fixa do reconhecedor pode diminuir as letras. Para investigar
esse efeito, comparar a mesma linha com e sem contornos na cópia de
análise, verificando em separado onde a borda toca a escrita.
A transformação permanece restrita ao ensaio local.

### Isolamento de contornos antes da releitura

Nos dois comandos de `evaluate_geometry.py`, acrescente `--mode contours`
para isolar contornos ou `--mode both` para alinhar a cópia após o
isolamento. Sem a opção, o ensaio anterior de alinhamento é mantido.
Os resultados de cada modo incluem o texto original e a nova leitura
por recorte. O ensaio não altera a página nem os dados congelados.

A máscara considera componentes escuros horizontais, longos e finos
que tocam a borda superior ou inferior. Rejeita componentes com colunas
espessas ou bifurcadas. Protege a vizinhança da tinta restante ao limpar
um pixel de franja. Foram alteradas quatro cópias entre os 35 recortes.
Na inspeção visual, as remoções ficaram fora das letras. Em アキバ帰りの
a linha inferior conectada à escrita permaneceu. Esse filtro não resolve
o caso geral de contato entre contorno e letra.

| Modelo e grupo | Direto | Isolamento | Isolamento e alinhamento |
| --- | ---: | ---: | ---: |
| EasyOCR, controles | 8/24 | 9/24 | 8/24 |
| EasyOCR, manuscritos | 1/11 | 1/11 | 1/11 |
| 48 px, controles | 19/24 | 19/24 | 19/24 |
| 48 px, manuscritos | 3/11 | 3/11 | 3/11 |

O ganho isolado foi コーデック. O EasyOCR trocava ー por hífen no
original. Após o alinhamento, voltou a errar e perdeu o diacrítico de
デ. As outras três cópias alteradas foram アキバ帰りの, インストール
e んだぞ!. Os resultados não justificam aplicar a transformação em
produção. Os 35 recortes já tinham sido examinados no ensaio anterior.
