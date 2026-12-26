# Inpainting de falas sobre arte (LaMa, CPU)

Na v2, o modelo roda no processo pai. A filha nativa seleciona as janelas na
primeira passagem e devolve pedidos pelo pipe privado. Quando há pedidos, o
pai roda o LaMa e envia as janelas e os patches pela mesma interface para uma
segunda passagem. O transporte [`VolatileRenderProtocol`](../../src/main/java/com/toonlira/translationgateway/infrastructure/rendering/VolatileRenderProtocol.java)
mantém essas trocas em memória. A configuração usa `GATEWAY_RENDERING_INPAINTING_MODEL_PATH`
e `GATEWAY_RENDERING_INPAINTING_THREADS`. O [porte para a v2](../architecture/volatile-pipeline-port.md)
registra os limites do runtime.

## Proteção de ícones em legendas divididas

Antes de enviar uma janela ao LaMa ou limpar o fundo plano, o
`PageRasterPainter` verifica se a caixa do OCR inclui duas faixas de texto
separadas por um traço. O `DividedCaption` procura uma borda fina à direita,
uma divisória contínua que admite inclinação e uma faixa vazia entre a
ilustração superior esquerda e as letras. A detecção usa apenas a geometria
e os pixels da página. O restante do fluxo continua igual quando a estrutura
não é reconhecida.

Para uma estrutura reconhecida, a tradução precisa caber nas duas áreas
livres. O compositor testa divisões nos espaços e escolhe a que maximiza a
menor fonte, respeitando o piso de leitura. Só então limpa os traços e sua
franja de um pixel dentro da máscara. O ícone, a divisória e a borda ficam
fora da limpeza. Se houver cor na área de escrita, uma região vizinha
interferir ou o texto não couber, o original fica na página e o manifesto
indica a ausência. O retângulo completo não vai ao LaMa nesse caso.

A regra cobre caixas alinhadas aos eixos de até 320 × 320 px, papel branco
opaco em tons de cinza e rótulos curtos com até 12 espaços. Desenhos livres,
títulos curvos e falas sobre rostos continuam fora desse detector.
`DividedCaptionTest` verifica a preservação em uma página do corpus e em
quadros sintéticos. A regressão de 50 páginas usa as entradas congeladas de
renderização, por isso a validação da segmentação nova é separada.

## Letras próximas à ilustração

Quando uma região isolada não cabe na composição plana e a arte entra pela
parte inferior da caixa, `OverlappingLettering` tenta separar uma única linha
de texto. O detector aceita caixas horizontais em papel branco opaco, em
tons de cinza. Na janela local de até 65.536 pixels, percorre apenas os
vizinhos horizontais e verticais dos núcleos escuros. Assim, um contato
diagonal causado pela suavização da imagem pode ser separado sem cortar
um traço contínuo.

A linha precisa ter pelo menos dois componentes de tamanho compatível com
letras e ocupar boa parte da largura. Traços que começam na metade superior
e continuam além da margem invalidam a máscara. Os que entram por baixo
delimitam a área livre para a tradução. A limpeza preserva a franja do
desenho e só começa depois que o compositor confirma que o texto cabe
acima dele com o tamanho mínimo legível. Não há chamada a modelo ou serviço
externo nessa etapa.

O teste `OverlappingLetteringTest` cobre um recorte real e casos sintéticos
de contato diagonal, ligação contínua, duas linhas, cor, transparência e
falta de espaço. A regra não recupera caracteres ausentes no OCR nem separa
letras fundidas a uma moldura contínua.

## Implementação inicial com armazenamento

Texto de **fala ou legenda** desenhado sobre a arte (fora de balão: "Thank you for finally calling it
Ubuntu!", "Now Akane... Fine then!!") era preservado em inglês. Agora, no modo de render `local`, a arte sob
ele é reconstruída e a tradução é escrita por cima (preto com contorno branco). **SFX continuam com o
desenho original** (decisão de produto de 2026-11-14).

Ligado só quando `GATEWAY_RENDERING_INPAINTING_MODEL_PATH` aponta para o modelo; vazio = comportamento
anterior (texto sobre arte preservado). Threads: `GATEWAY_RENDERING_INPAINTING_THREADS` (padrão 4).

## Modelo

- LaMa (big-lama), porta ONNX **Carve/LaMa-ONNX** `lama_fp32.onnx`, revisão
  `c3c0c9e468934d62e79c329e35d82dd09ff8c444`, SHA-256
  `1faef5301d78db7dda502fe59966957ec4b79dd64e16f03ed96913c7a4eb68d6` (verificado antes de carregar).
- Licença **Apache-2.0** (código original advimman/lama também Apache-2.0); pesos treinados no Places2
  (CC BY 4.0) — atribuição recomendada aos autores do Places2.
- Não versionado: baixar para `.local/inpainting/` (ignorado pelo Git). ~200 MB, ~+200 MB de RAM no worker.
- Entrada fixa 512×512 (`image` RGB 0–1, `mask` 0/1); saída RGB 0–255.

### Instalação local

No diretório do módulo, execute `scripts/local/install-lama.sh` para
baixar a revisão indicada acima. Em uma VM sem acesso ao Hugging Face,
use `scripts/local/install-lama.sh /caminho/lama_fp32.onnx` com uma cópia
local dos mesmos pesos. O script confere o SHA-256 antes de publicar o
arquivo no diretório ignorado pelo Git na raiz do repositório. Recusa
sobrescrever uma instalação divergente. Os scripts locais do worker e
do modo volátil procuram o modelo nesse caminho ao iniciar.

Para exercitar o modelo com as entradas congeladas, a partir de `api`,
use um diretório de saída separado do replay por mediana.

```bash
out="$(mktemp -d)"
LEFTOVER_PROBE="$out" ./mvnw -pl apps/translation-gateway -am test \
  -Dtest=LeftoverCalibrationProbe -Dsurefire.failIfNoSpecifiedTests=false
```

## Bancada (Ryzen 7 9700X, 4 threads)

| Variante | Tempo por região | Observação |
|---|---|---|
| `lama_fp32.onnx` (199 MB) | ~0,85 s | escolhida |
| `lama_int4_int8.onnx` (36 MB) | ~1,03 s | mais lenta em CPU (dequantização) |

Uma página tem tipicamente 0–3 falas sobre arte.

## Fluxo

1. `ProcessRenderingTaskUseCase` marca **dicas de legenda** (`CaptionFilter`): tradução diferente do
   original, ≥ 2 tokens diferentes com letras e, se houver léxico do idioma, ≥ 60% deles palavras.
   Japonês/chinês (sem espaços): ≥ 4 letras com kanji ou ≥ 6 só em kana, ≥ 3 letras diferentes e sem
   unidade repetida — 「※ウブントゥですよ」 é legenda; 「ひゅるる」, 「カタカタ…」, 「ドキドキ」 são SFX.
   Onomatopeia repetida ("clatter clatter"), palavra única e não-palavras ficam de fora.
2. `PageRasterPainter` só aplica o inpainting quando a dica existe **e** a máscara do balão confirma texto
   sobre arte (`enclosedInk < 0,25`) **e** há inpainter (modo local). Senão, comportamento anterior.
3. `LamaInpainter`: janela quadrada ≥ 2,5× a caixa (contexto), reduzida a 512, máscara = caixa OCR + 4 px;
   o resultado volta ao tamanho da janela e **só os pixels que o modelo mudou** (+2 px) são escritos —
   o resto mantém o original, sem "remendo" retangular de tom diferente.
4. Texto composto na caixa inscrita do polígono, recortado à caixa reconstruída, com contorno.
5. Falha do modelo → região preservada (como sem inpainting).

## Protocolo por arquivos do ciclo anterior (2026-11-15)

O render isolado roda num processo filho sem acesso nativo e com memória limitada (decisão de
segurança): só ele decodifica a página. Por isso o LaMa (ONNX, nativo) **não** vai para o filho:

1. O pai (worker) marca o diretório de staging com `inpaint.enabled` quando tem o modelo.
2. **1º passe do filho**: o pintor pede as janelas como sempre, mas um `Recorder` só as grava em
   `inpaint-request.bin` (geometria + 512×512 RGB cru + máscara 0/1, até 8 janelas) e as recusa; o resultado
   desse passe é o fallback completo (letra original nas falas sobre arte).
3. **Pai**: valida o arquivo (tamanho exato, máscara 0/1, geometria coerente) e roda o modelo só nesses
   números — nunca vê a imagem codificada; grava `inpaint-patches.bin`.
4. **2º passe do filho**: um `Replayer` recebe os pedidos na mesma ordem, confere a geometria da janela e
   aplica a resposta com a mesma regra do modo local (`InpaintWindow.apply`). Diferença de geometria ou falha
   do modelo → aquela fala fica com a letra original.

Custo: um 2º lançamento do filho só em páginas com fala sobre arte. Arquivos versionados, sem serialização
Java. Validado com JVM-filho real e o codec WebP real (`IsolatedInpaintingEndToEndTest`); o pixel final é
idêntico ao do modo local (`InpaintExchangeTest`). Na mesma mudança, o pedido ao filho passou a levar as
**dicas de fala e os balões detectados** — antes o filho pintava sem eles (máscara sem limite de balão).
Produção ainda tem o render desabilitado (`infra/terraform`).

## Validação real (Ubunchu! ch02, en→pt-BR)

- p.03 "Thank you for finally calling it Ubuntu!" → "Obrigado por finalmente chamá-lo Ubuntu!" sobre o
  vão entre quadros reconstruído.
- p.04 "Now Akane... Fine then!! Ubunchu it is..." → traduzido; a borda do quadro que o texto cruzava foi
  reconstruída. Os "clatter" (SFX) permanecem desenhados.

## Limites conhecidos

- Janelas grandes (faixas longas) passam por 512 px e voltam: detalhe fino reconstruído sai suave.
- Retícula sob o texto é reconstruída de forma aproximada. Balões com fundo de retícula (≥ 15 pontos de tinta
  em volta do texto) também passam pelo LaMa em vez do preenchimento liso; não há exemplo real nas amostras
  (Ubunchu! não tem fala sobre retícula), só o teste sintético.
- Espaço antes de pontuação após termo protegido ("Ubuntu !") vem da etapa de tradução, não daqui.

## Letreiros à mão e fala que não cabe no papel (2026-11-15)

- **Letreiro** (`CaptionFilter.letterings`, dica `letteringHints`): frase (≥ 8 letras com kanji, ou ≥ 3
  palavras) que o detector não vê como texto (`unknown`) **ou** desenhada bem maior que a letra da página
  (sqrt(área/letras) ≥ 1,8× a mediana). Com inpainter: LaMa apaga, a tradução vai em **Noto Sans Black**
  (pacote verificado `noto-sans-1.2`, OFL, mesma revisão da Regular; destinos ja/ko/zh-Hans/zh-Hant usam
  Noto Sans CJK Black, +~68 MB na imagem) com contorno branco largo, no tamanho da
  própria caixa e **inclinada** como o polígono do OCR (até 0,5 rad); fica fora da mediana/teto/piso das falas.
  Onomatopeia curta continua SFX. Real: pág. 01_03 「ターミナルがあれば全てが」 → "Com um terminal, tudo…".
  O final 「上手くいく」 continua em japonês: **nem o OCR nem o detector o leem** (não é um pedaço partido do
  grupo); recortado sozinho com moldura, o OCR lê só 「上手く」 e puxa o balão vizinho — sem regra geral segura.
- **Fala que não cabe no papel**: fala com dica que o caminho liso não consegue encaixar nem crescendo no balão
  (letra sobre papel cortado por linhas de velocidade, sem interior de balão contínuo) passa pelo LaMa e é
  reescrita na própria caixa, em vez de ficar sem tradução.
- As duas dicas também viajam ao filho isolado (`RenderSubprocessProtocol`).


## Bancada de segmentação semântica — 20/12/2026

Experimento local para as [regiões preservadas sobre arte](visual-regression.md#segmentação-de-oito-regiões-sobre-arte-em-20122026).
Não altera a API, o worker, a contagem de ausências ou o caminho automático do leitor.
O script usa exclusivamente as páginas do corpus versionado. Não envia imagens, não
obtém credenciais e não baixa pesos durante a execução.

O [script de revisão](../../scripts/regression/semantic_review.py) lê a saída
`seg` do detector em uma janela de 1024 × 1024, retorna à resolução do recorte e
separa os componentes conectados. Exige que mais de 55% de um componente pertença à
região com confiança acima de 0,5. O contorno usa 0,35 para manter traços tênues.
A segunda passagem completa traços escuros ligados ao texto. A dilatação para no
limite dos outros polígonos e das linhas horizontais e verticais longas. Um filtro
de 50 px confundiu letras verticais com molduras, por isso a bancada usa 80 px.
A faixa de 7 px cobriu o contorno branco que ainda aparecia com 4 px. São
parâmetros experimentais, ainda sensíveis à resolução.

O LaMa recebe RGB e máscara em 512 × 512. Só os pixels selecionados retornam à
imagem. Uma comparação local exige igualdade fora da máscara e nas áreas protegidas.
O teste Java opcional usa o compositor do gateway no recorte revisado. Força a dica
de letreiro e injeta o fundo pronto pelo ponto de extensão de inpainting. Verifica
que o compositor usou o fundo e respeitou as áreas protegidas. A nova letra pode
ocupar papel fora da máscara de remoção. Esse teste não verifica o posicionamento
de uma página inteira nem a tradução linguística.

### Reprodução

Partindo de `api/apps/translation-gateway`, use uma pasta local ignorada pelo Git.
A bancada foi exercitada no macOS ARM64 com Python 3.9, Java 25 e quatro threads
ONNX por sessão. Os modelos ficam fora do Git e são verificados por SHA-256.
Use `text.onnx` para o [Comic Text Detector](https://huggingface.co/mayocream/comic-text-detector-onnx/tree/a5d67ec772adef819ef5b0e7aa701fcf4c8bf74a)
e `lama.onnx` para o [LaMa FP32](https://huggingface.co/Carve/LaMa-ONNX/tree/c3c0c9e468934d62e79c329e35d82dd09ff8c444).
A instalação abaixo acessa a internet. As etapas seguintes rodam localmente.

```sh
work="$PWD/../../../.local/bench/semantic"
mkdir -p "$work"
python3 -m pip install --target "$work/lib" Pillow==11.3.0 numpy==2.0.2 onnxruntime==1.19.2 opencv-python-headless==5.1.0.95
curl -fL https://huggingface.co/mayocream/comic-text-detector-onnx/resolve/a5d67ec772adef819ef5b0e7aa701fcf4c8bf74a/comic-text-detector.onnx -o "$work/text.onnx"
curl -fL https://huggingface.co/Carve/LaMa-ONNX/resolve/c3c0c9e468934d62e79c329e35d82dd09ff8c444/lama_fp32.onnx -o "$work/lama.onnx"
```

Use um novo destino por rodada. O número após o nome da amostra é o índice da região a partir de zero.

```sh
export PYTHONPATH="$work/lib:$PWD/scripts/regression"
output="$(mktemp -d "$work/run.XXXXXX")/review"
python3 scripts/regression/test_semantic_review.py
python3 scripts/regression/semantic_review.py "$work" "$output" \
  ubunchu-ja-ch01-p01:5 ubunchu-ja-ch01-p04:1 ubunchu-ja-ch01-p04:13 \
  ubunchu-ja-ch01-p06:8 ubunchu-ja-ch01-p06:12 \
  pepper-carrot-en-ep06-p01:7 pepper-carrot-ja-ep06-p01:7 ubunchu-ja-ch01-p03:15
```

Confira `index.html`, as máscaras e os arquivos `*-protected.png`. Para verificar
a composição de recortes selecionados e atualizar a galeria, execute na mesma sessão:

```sh
(cd ../.. && ./mvnw -o -pl apps/translation-gateway test -Dtest=SemanticBackgroundReviewIT \
  -Dsemantic.review="$output" -Dsemantic.selected=ubunchu-ja-ch01-p04-1,ubunchu-ja-ch01-p06-12)
python3 -c 'import json,sys; from pathlib import Path; from semantic_review import gallery; p=Path(sys.argv[1]); gallery(p,json.loads((p/"metrics.json").read_text()))' "$output"
```

### Resultado e limites

| Amostra | Decisão da revisão |
|---|---|
| Ubunchu! 01/04, 1 | Fundo e efeito inclinado utilizáveis na prévia. Conferir a continuação do efeito junto à outra região. |
| Ubunchu! 01/06, 12 | A moldura ficou intacta. O título recomposto contém uma grafia suspeita na tradução congelada. Revisar OCR e idioma. |
| Ubunchu! 01/01, 5 | Rejeitar. O detector cobriu apenas partes do logotipo colorido. |
| Ubunchu! 01/04, 13 | Rejeitar. A arte inventada atrás do efeito repetido é instável e a tradução exige revisão. |
| Ubunchu! 01/06, 8 | Rejeitar. A máscara mistura fala e comandos junto ao cabelo. Separar os blocos antes de recompor. |
| Três controles já recuperados | Manter a solução anterior. No rótulo da página 03 o LaMa deixou marcas claras. |

A falta de alteração em polígonos vizinhos não comprova fidelidade dentro da máscara.
As linhas curvas e diagonais e a arte que não recebeu polígono de OCR continuam em
risco. A bancada não autoriza substituir o render atual nem distribuir os pesos.

### Roteamento híbrido na bancada

Gere um diagnóstico novo da mesma revisão das páginas. O teste usa o
renderizador normal, incluindo a remoção de traços isolados, e registra os
índices ausentes do manifesto em `missingIndices`. Use as variáveis `work`
e `PYTHONPATH` da seção acima.

```sh
base="$(mktemp -d "$work/baseline.XXXXXX")"
output="$(mktemp -d "$work/hybrid.XXXXXX")/review"
(cd ../.. && DUMP_VISUAL="$base" ./mvnw -o -pl apps/translation-gateway test -Dtest=RealPageRegressionTest)
python3 scripts/regression/semantic_review.py "$work" "$output" --baseline "$base" \
  ubunchu-ja-ch01-p01:5 ubunchu-ja-ch01-p04:1 ubunchu-ja-ch01-p04:13 \
  ubunchu-ja-ch01-p06:8 ubunchu-ja-ch01-p06:12 \
  pepper-carrot-en-ep06-p01:7 pepper-carrot-ja-ep06-p01:7 ubunchu-ja-ch01-p03:15
```

Com `--baseline`, o detector só recebe regiões ausentes. A bancada mantém
o render atual nas demais. Máscaras vazias, muito coloridas, separadas em
vários blocos significativos ou alongadas além de meia janela do LaMa são
rejeitadas antes da reconstrução. Após a inferência, mudanças em pixels
protegidos, excesso de bordas ou ausência de mudança impedem a composição.
O recorte de fundo permanece original nos casos rejeitados. A galeria
sinaliza `review` para revisão humana. O teste de composição recusa os demais.

Na amostra de oito regiões, três seguiram com o render atual e três foram
rejeitadas antes do LaMa. Duas seguiram para revisão, sem alteração em
polígonos vizinhos. Esses critérios ainda precisam de validação em outras
obras antes de automatizar a aplicação no processo nativo.
