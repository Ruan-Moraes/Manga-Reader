# Renderer — contratos e plano do primeiro incremento

Na v2, [`VolatileRenderPort`](../../src/main/java/com/toonlira/translationgateway/application/port/VolatileRenderPort.java)
recebe bytes em memória e retorna WebP e metadados para a mesma resposta HTTP.
O manifesto contém `quality` e `terms`. O
[`RenderManifestService`](../../src/main/java/com/toonlira/translationgateway/application/RenderManifestService.java)
serializa e valida o JSON. O [contrato volátil](../../../../../docs/volatile-processing-architecture.md)
define a fronteira de conteúdo e a validação no aparelho. As seções de plano,
porta por arquivos e persistência abaixo preservam o desenho inicial.

MOB-FEAT-020, TASK-001, iniciada após 019 `verification-pending` e 020
`approved/open`, agora em execução. Execução incremental autorizada por Ruan. Esta parcela define
contratos e validação; não desenha imagens, carrega fontes/codec, cria bean ou
liga renderer ao worker. Não envia mídia ou chama providers.

## Plano antes do código

1. Testes sintéticos de entrada/saída antes dos tipos, esperando compilação
   vermelha por contratos ainda ausentes.
2. Tipos imutáveis no domínio, com limites e falhas sanitizadas, sem Spring,
   Jackson, AWT ou SDKs. Porta com paths locais fora dos objetos de domínio.
3. Entrada construída pela associação do OCR `1.0` com o resultado validado
   da tradução, conferindo job/par/IDs/ordem/dimensões. Copiar coleções e
   geometria; não modificar qualquer texto ou manifesto anterior.
4. Saída com metadados da imagem final e manifesto próprio `1.0`: hash/bytes/
   MIME/dimensões, versões, hashes de origem, fonte/target, região/ordem/textos/
   polígonos e flag overflow. Fallback mantém tradução completa, não substring.
5. Serialização estrita e verificação do contrato de bytes entregues com
   `RenderManifestService`; testes/gates e evidência parcial. As demais tasks
   continuam abertas; nenhum critério integral do renderer é aprovado só por contratos.

## Políticas versionadas

`clean-box-1.0` é a política histórica (compressão método 4).
`clean-box-1.1` usou compressão método 0, com os mesmos pixels lossless/exact e qualidade de configuração 100.
`clean-box-1.2` (2026-11-16) é a política corrente: mesma compressão; o piso de fonte do contrato passa de 12 para
**8 px** (legibilidade absoluta) e o mínimo de cada região é `min(12, tamanho do letreiro de origem)`, com o
tamanho estimado por √(área do polígono ÷ letras). Em digitalização de alta resolução (letreiro ≥ 12 px) nada
muda; em scan pequeno (Jungle Comics, 975 px de largura, letreiro ~10 px) o texto pode acompanhar o original em
vez de ficar sem tradução.

**Hifenização (último recurso da página)**: quando uma região não cabe nem com palavras inteiras, nem na fonte
mínima, nem crescendo pelo balão, as palavras podem quebrar nas sílabas do idioma de destino, com hífen desenhado
no fim da linha (padrões TeX `hyph-utf8` em `resources/hyphenation`, mínimos de letras antes/depois lidos do
arquivo de cada idioma; nunca dentro de URL, e-mail ou caminho). Português, espanhol e inglês têm padrões; os
demais destinos mantêm só palavras inteiras. O esforço foi reduzido
para resolver a alocação do JPEG máximo sem elevar caps ou alterar a imagem.
Java FFM e CLI usam a versão, sem fallback silencioso entre métodos.
O piso absoluto é de 8 px. O teto é de 48 px para falas e de 256 px para
letreiros, com padding de 2 px. A saída é `image/webp` **lossless**, até 64 MiB;
o manifesto tem até 4 MiB. A entrada
preserva os limites atuais: JPEG/PNG/WebP, 12 MiB, 12.000 pixels por dimensão e
80 milhões de pixels. A política aceita um snapshot com limites de mídia mais
restritos, para respeitar capabilities/configuração na integração futura.

O mínimo confortável de 12 px é uma regra de execução. A adequação visual
depende de fixtures e revisão por tipo de página. A política de bytes é explícita: um
arquivo que não caiba falhará inteiro; não reduzir qualidade, resolução ou
truncar texto silenciosamente. Limites de fonte não são tamanho da fonte na UI.

A escolha lossless atende o diff fora dos polígonos sobre os pixels decodificados;
bytes diferentes do original JPEG são esperados. A especificação do formato
descreve preservação exata de ARGB, inclusive RGB de pixels transparentes; o
adapter deverá provar isso em round-trip e não presumir configuração `exact`
do encoder. [Especificação WebP](https://developers.google.com/speed/webp/docs/webp_lossless_bitstream_specification).

## Domínio e porta no primeiro incremento

- `RenderPolicy`: versão e limites de entrada/saída/fonte; a compressão não
  oferece opção com perdas para enfraquecer AC-001.
- `RenderSource`: metadados verificados do original, sem chave de objeto/path.
- `RenderRequest`: job/par, hashes original/OCR/tradução, dimensões e regiões
  imutáveis com ID, ordem, texto fonte/traduzido e geometria original.
- `RenderedImage`: metadados do arquivo final, não afirma ter lido seus bytes.
- `RenderManifest`: associação exata com uma colocação por ID, overflow/font
  válidos e texto integral; resultado sempre na ordem original.
- `RenderPort`: recebe cópia privada local validada e request; retorna path
  temporário de saída e manifesto. O chamador futuro verificará bytes/hash
  e propriedade dos paths antes de upload/commit. Não há implementação agora.
- `RenderValidationException`: somente código interno, sem causa/conteúdo.
  Nenhum código HTTP novo ou mudança de `/v1` nesta parcela.

Hashes fornecidos são metadados confiáveis do chamador: a validação de domínio
confere formato/vínculo, não autenticidade do arquivo. A integração terá de
reler mídia/manifests limitados e comprovar seus hashes antes da reserva.
`toString()` não expõe texto, IDs, job, hashes, caminhos ou chaves.

## Manifesto final — contrato de bytes

JSON UTF-8, versão `1.2` (2026-11-15: campo `kept`; 2026-11-19: campo `terms`), separado dos artefatos OCR/tradução
existentes:

- `version`, `policyVersion`, `jobRef`, `sourceLanguage`, `targetLanguage`;
- `originalSha256`, `ocrSha256`, `translationSha256`;
- `image`: `mimeType`, `byteSize`, `widthPx`, `heightPx`, `sha256`;
- `regions`: `id`, `readingOrder`, `sourceText`, `translatedText`, `polygon`
  (quatro vértices normalizados `x`/`y`), `overflow`, `fontSizePx`, `kept` (original mantido **de propósito**:
  texto desenhado que não é fala — onomatopeia, tela, placa —; só com `overflow=true`);
- `terms` (1.2): nomes do capítulo que valeram para a página, `{source, target}`, no máximo 64.
  A v2 usa a tradução da sessão em memória e o campo fica vazio sem `contextRef`.
  Veja o [contrato do glossário](../../README.md#providers-e-conteúdo);
- `quality`: `status` (`OK` | `NEEDS_REVIEW`) e `issues` (`TEXT_NOT_RENDERED`,
  `ALL_TEXT_NOT_RENDERED`, `TEXT_TOO_SMALL`), derivados de `overflow`, `fontSizePx` e do polígono e revalidados
  no decode. `TEXT_TOO_SMALL` (2026-11-18): alguma tradução desenhada abaixo de 0,4 × o tamanho da letra de
  origem (√(área da caixa ÷ letras)). No corpus de validação isso marca 5 de 50 páginas: um título refeito a 1/3
  do tamanho, legendas a 13 px ao lado de kana de 40 px. Fala comum nunca é marcada. Região `kept` (como região com
  tradução igual ao original) não conta como texto não renderizado.
  Não bloqueia a entrega: o job continua `READY`.
- No contrato anterior, `ReadyResult.quality` (OpenAPI `PageQuality`, opcional) pode representar o
  estado gravado. Na cadeia atual, a V12 acrescenta à
  etapa `RENDERING` só `rendered_text_region_count` (regiões cuja tradução difere do original) e
  `rendered_text_missing_count` (dessas, quantas mantiveram o original); status e issues são
  derivados por `PageQuality.of(RenderTextCounts)`, a mesma regra do manifesto. Resultados
  renderizados antes da V12 não têm contagens e a API antiga omite `quality`.
  A V13 acrescenta `rendered_text_small_count` (das regiões desenhadas, quantas ficaram pequenas demais), com
  CHECK entre 0 e as desenhadas, e só junto das contagens da V12. Linhas anteriores à V13 ficam nulas e não
  reportam letra pequena.
- **Sem `LEFTOVER_TEXT` (calibrado em 2026-11-18, não entrou no contrato).** A ideia era marcar a página quando a
  letra original continua visível depois do LaMa. A medida foi: dos pixels de tinta (luma abaixo de
  min(110, papel − 60)) dentro da máscara que o LaMa reconstrói, a fração que voltou igual (distância de cor < 40).
  Ela foi rodada com o LaMa real nas 66 páginas fixture por `LeftoverCalibrationProbe`
  (`LEFTOVER_PROBE=<pasta>`). Nenhum limiar separa bom de ruim:
  - Jungle 73 sai limpo e mede 0,70: o modelo refaz igual o cabelo e as linhas de desenho dentro da máscara.
  - A faixa preta de Planet 73 mede 0,51, e nem é sobra de letra: é fundo escuro refeito sob o texto.
  - A sobra que se vê de fato (letreiramento japonês grande ao lado da tradução, Ubunchu p03) fica fora do
    polígono do OCR, portanto fora da máscara, e mede 0,001.

  O defeito real é de cobertura do polígono, não de inpainting. Um código no contrato só faz sentido com uma
  medida da letra fora do polígono, que hoje não existe.

Política de composição (`clean-box-1.1`+, auditoria Ubunchu! 2026-11-14):
região cujo texto não cabe (`overflow=true`) **não é limpa** — os pixels
originais permanecem, em vez de um balão apagado. A fonte de cada região é
limitada a 1,35× a mediana das regiões da página (com 3 ou mais regiões).
Piso relativo: região que sai abaixo de 0,75× a mediana (ou em `overflow`) é
recomposta numa caixa expandida a partir da caixa inscrita para o fundo liso ao
redor (distância de cor ≤ 30 da cor de limpeza; até max(altura inicial, 2× o
piso) por lado). A expansão para em tinta (borda do balão, arte), na borda da
imagem, a 4 px do retângulo de qualquer outra região e em caixas já expandidas
por outra região. Até 8 px do próprio polígono, ruído de compressão JPEG (não
tinta, distância ≤ 120) não bloqueia. O plano expandido só é aceito se a fonte
aumentar; a caixa expandida é preenchida inteira com a cor de limpeza (apaga o
halo) e o texto é recortado a ela. Fundo texturizado não expande — a região
mantém o resultado anterior.
Origem japonesa/chinesa/coreana tem também um piso pela própria letra: tamanho
do glifo estimado por sqrt(área / caracteres) da caixa do OCR, × 0,75 (limitado
ao teto). Colunas verticais são estreitas; a mediana da página, feita dessas
colunas, não percebe que o português horizontal saiu pequeno. A expansão parte
da caixa inteira e também das faixas centrais de 60% e 35% da altura, que
alargam primeiro e depois crescem na vertical (num balão oval, as pontas de uma
coluna alta já encostam na borda curva); vence a maior fonte.

**Balão com retícula**: a máscara conta pontos de tinta minúsculos (≤ 12 px) cercados pelo fundo e fora do
polígono; com 15 ou mais o fundo é retícula. Pintar a cor de limpeza apagaria a retícula sob o texto (remendo
liso), então, havendo inpainter (render `local`), o texto traduzido nesse balão é apagado pelo LaMa e reescrito
em preto com contorno, como texto sobre arte. Ruído JPEG (claro, não tinta) não conta. Sem inpainter: como antes.

**Máscara do balão** (substitui o preenchimento do polígono inteiro e o antigo
fringe): por região, numa janela de 12 px em volta do polígono, o interior do
balão é o maior componente liso (4-conexo, distância ≤ 30 da cor de limpeza)
dentro do polígono; letras de origem são blobs não-lisos (8-conexos) cercados por
ele **e que tocam o polígono**. Só interior do balão dentro do polígono + letras
cercadas são limpos; borda do balão, arte e SFX fora do balão alcançam a borda da
janela e ficam intactos, mesmo quando o polígono OCR passa da borda. A caixa de
layout é a caixa inscrita encolhida até cair só em pixels permitidos, e o texto é
recortado a ela. Região coberta por outras (sem amostra de entorno) usa o
polígono inteiro, como antes.

**Original preservado** (`overflow=true`, `fontSizePx=0`), além de texto que não cabe:
- tradução igual ao original após normalizar espaços/caixa ("AKANE!", "FREEK",
  "PAH-"): a letra original fica; **não** conta como `TEXT_NOT_RENDERED`;
- menos de 25% da tinta de origem dentro do polígono cercada pelo balão (texto
  sobre arte ou borda de quadro): conta como `TEXT_NOT_RENDERED` (`NEEDS_REVIEW`).

O layout tenta preservar palavras inteiras (`requireNextWord`). Quando a regra
de hifenização da política se aplica, o renderer pode usar uma quebra silábica.
Se o texto continuar sem caber, a região preserva o original.

Halo de compressão: pixels até 8 px do polígono com distância de cor entre 6 e
120 (ruído JPEG em volta do texto original, que vira um contorno retangular ao
lado do preenchimento liso) também são limpos, só no interior do balão ou em
pontinhos isolados, exceto a até 2 px de tinta que permanece (antialiasing de
borda/arte), dentro da caixa de outra região, ou quando mais de 40% da faixa é
não-lisa (retícula/gradiente). Máscara e halo de todas as regiões são calculados
no raster intacto, antes de qualquer pintura.

O encoder usa stream limitado antes da materialização final: escapes JSON
contam nos bytes. Um texto válido nos limites UTF-16 ainda pode exceder o teto
de 4 MiB após escape; nesse caso falha inteiro, sem truncamento. `overflow=true`
usa `fontSizePx=0`; não afirma que uma tradução foi desenhada parcialmente.

O decoder exige hash esperado e request/metadata da imagem verificados pelo
chamador. Rejeita UTF-8 inválido, UTF-16, campos desconhecidos/ausentes/nulos,
coerções escalares, números fracionários para inteiros, chaves duplicadas e
tokens posteriores. Confere job, par, política, todos os hashes, imagem,
texto, geometria e ordem integralmente antes de reconstruir o contrato.
JSON não executa markup. A validação do manifesto não substitui a inspeção
dos bytes da imagem final.

## Persistência planejada no ciclo anterior

- Banco escolhido: PostgreSQL existente para estados/locks e bucket privado
  para imagem/texto; nenhum MongoDB, texto/região no PostgreSQL ou SQL novo.
- Modelo BCNF desta parcela: nenhuma tabela/coluna/entidade persistida é
  criada. As dependências existentes `(job_id, stage) → metadados da etapa`
  e `job_id → pedido ACK` permanecem intactas.
- Integridade: PKs, FKs cascade, CHECKs/unicidades V1–V5 preservados.
- Índices: nenhum novo; não existe consulta nova ou índice redundante.
- Derivados: nenhum contador ou cache.
- Migration/código: nenhuma V6 neste incremento de contratos. Antes da
  TASK-005, modelar explicitamente como imagem e manifesto serão vinculados à
  etapa `RENDERING`, com metadados de integridade e commit atômico; atualizar
  repository/cleanup/consulta/testes conjuntamente e validar a cadeia PostgreSQL.
  Este documento não antecipa tabela/coluna ainda não escolhida.

## Recursos e pendências do primeiro ciclo

Noto Sans/Noto Sans CJK foram empacotadas no incremento local posterior,
com versão/hash, SIL OFL, atribuição e loader verificado; ver
[fontes da renderização](rendering-fonts.md). Esta seção não altera a fotografia
histórica da entrega inicial de contratos.
A distinção de fontes CJK por destino é importante; não confundir chinês
simplificado/tradicional pelo idioma fonte. [Distribuição do autor](https://github.com/notofonts/noto-cjk/blob/main/Sans/README.md)
e [licença/release notes](https://github.com/notofonts/noto-cjk/blob/main/Sans/NEWS.md).

O adapter Java das ferramentas oficiais libwebp foi testado localmente; ver
[preparação do codec](rendering-codec.md). Seu empacotamento por plataforma e
profiling continuam pendentes. A seleção não foi baseada apenas em busca. O projeto
[webp-imageio](https://github.com/gotson/webp-imageio) está arquivado; os plugins
[TwelveMonkeys](https://github.com/haraldk/TwelveMonkeys) e
[NightMonkeys](https://github.com/gotson/NightMonkeys) documentam leitura, não
escrita WebP. Um adapter de encode precisa ser efetivamente verificado com
libwebp atual e plataformas de execução; não usar plugin de decode como encoder.
Nenhuma dependência foi instalada ou automaticamente baixada em teste comum.
O opt-in usa somente executáveis previamente preparados, com versão/hash explícitos.

Caixa limpa, composição raster e adapter de arquivos locais estão
codificados/testados; ver [geometria](rendering-paint.md),
[texto/fallback](rendering-text.md) e [arquivos](rendering-files.md).
A [persistência](rendering-persistence.md) acrescenta reserva/commit dos dois
artefatos e ACK/cleanup transacionais. Empacotamento do codec, memória nativa,
retenção do original, orquestração/READY no worker e URLs assinadas ainda são
trabalho da 020. O repository não é um pipeline de resultado ativo.
Aquisição, commit/READY local, envio do ACK e reader continuam na 021 bloqueada.
Layouts experimentais não alteram este contrato nem fornecem geometria alternativa.
