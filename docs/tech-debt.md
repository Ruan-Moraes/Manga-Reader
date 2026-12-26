# Toonlira — Dívidas Técnicas

> Revisão do índice e dos status em 26 de dezembro de 2026.
>
> Este arquivo é a **única fonte ativa** para as dívidas técnicas do projeto.

---

## Pendências ativas

Índice rápido das pendências. Itens resolvidos saem deste arquivo (o histórico
fica no git); aqui só permanecem dívidas abertas, adiadas ou com resíduo.

| Área | Itens com ação ou acompanhamento pendente |
|---|---|
| Qualidade | DT-79 (integridade das verificações de tradução e mobile) |
| Produção e infraestrutura | DT-03 (CI/CD), DT-09 (conteúdo legal), DT-21 (validação da migração em staging), DT-59 (notas operacionais de refresh token) |
| Produto e governança | DT-44 (extensão experimental de layout semântico no gateway) e DT-74 (default de analytics comportamental) |
| Arquitetura e persistência | DT-50 (drop pós-deploy das tabelas legadas do fórum `V33`) e DT-67 (sessões analytics multiaba/offline) |
| Pipeline de tradução | DT-76 (renderização híbrida), DT-77 (cotas e preço) e DT-78 (qualidade visual) |

> **Decisão 2026-05-16**: o projeto ainda **não vai a produção**. Itens que exigem
> infraestrutura grande (CI/CD, observabilidade, conteúdo legal vinculante) foram
> **adiados como não-bloqueantes** — permanecem listados, mas não serão implementados
> nesta fase. Itens só-código foram resolvidos.

---

## Registro detalhado por item

### DT-02: Cobertura de componente e E2E

**Resolvido em 2026-12-26.** Além das suítes de componentes e hooks com Vitest +
Testing Library + MSW v2, o workspace web conta agora com suíte E2E real em
Chromium via `@playwright/test` ([`playwright.config.ts`](../web/apps/toonlira/playwright.config.ts)
e [`e2e/`](../web/apps/toonlira/e2e/auth.spec.ts)), integrada ao job `web` de
[`verification.yml`](../.github/workflows/verification.yml). Os cenários cobrem
redirecionamento de rota protegida, login RHF+Zod, refresh silencioso em `401`
e logout; busca global, catálogo `/genres`, detalhes da obra e leitor de
capítulos; biblioteca, perfil com aba de grupos seguidos e edição de bio; e
fórum, criador de tópicos e expansão sob demanda de threads profundas de
comentários. Convenções documentadas no [guia de testes](testing.md).

---

### DT-03: Pipeline de entrega — **Adiado (não-prod)**

Os workflows de PR executam [verificação documental](../.github/workflows/documentation.yml)
e [builds e testes do monorepo](../.github/workflows/verification.yml).
O pipeline de entrega ainda precisa de publicação, credenciais,
observabilidade e rollback conforme o [plano de implantação](deployment-plan.md).

---

### DT-09: Conteúdo placeholder em páginas legais — **Parcialmente resolvido**

Termos de Uso / Privacidade / DMCA / Contato com placeholder. Estrutura/UI/i18n
**prontas** (LegalShell + LegalSection + LegalCrossLinks, rotas registradas e
alcançáveis, chaves em pt-BR/en-US/es-ES). Em 2026-09-03, a empresa, o endereço e
os e-mails fictícios foram removidos; as páginas agora identificam Ruan Moraes
como operador, publicam o contato real e exibem aviso explícito de rascunho.
Termos e Privacidade receberam a versão operacional 1.0 em 2026-09-07, com
processamento remoto, Google Cloud, retenção e direitos LGPD explicitados nos
três idiomas. As rotas estão publicadas em `toonlira-rm.firebaseapp.com`. Falta
a aprovação final do operador e, para uso público de maior risco, revisão por
profissional jurídico. DMCA e Contato continuam identificados como rascunho.

---

### DT-21: Migração V009 nunca validada contra Mongo de produção

**Descrição**: `V009MigrateChaptersToCollection` (DT-17 — move
`titles.chapters[]` embedded para coleção `chapters`) só foi exercitada via
TestContainers (migra + idempotente + título sem chapters). O projeto nunca
foi a produção; a migração roda no **boot da aplicação** (Mongock) e ainda
não enfrentou dados reais/volume.

**Impacto**: risco residual no primeiro deploy — documentos legados
inesperados (chapters malformados, `_id` não-String, títulos com milhares de
capítulos) podem se comportar diferente do dataset de teste. Mongock **não é
transacional** no projeto: falha no meio deixa estado parcial.

**Estado (2026-05-18) — lado-código fechado**:
1. Logging de auditoria implementado (`@Slf4j`: início, `debug` por título,
   totais finais, "nada a migrar").
2. **Validação pela orquestração real do Mongock** —
   `V009MongockIntegrationTest` roda o **runner do Mongock** (não
   `execute()` direto) contra Mongo TestContainers, semeando dados em
   **formato legado** (`titles.chapters[]` embedded) antes do contexto subir.
   Cobre os riscos citados aqui: `_id` não-String (`ObjectId` → `titleId` via
   `toString()`), elemento malformado no array (ignorado), volume grande
   (2000 capítulos, `insertMany` em lote), `chapters: []` vazio, título sem
   chapters intocado. Assere invariante `sum == chapters.count()`, ausência de
   `titles.chapters`, registro no `mongockChangeLog` e **idempotência real**
   (reboot do runner não reprocessa — guarda de changelog).

**Resíduo — só infra (não fechável em código)**: validação contra **dump real
de produção** em staging. Runbook antes do primeiro deploy que aplicar V009:
1. Restaurar dump representativo de prod em staging.
2. Subir a aplicação (Mongock roda V009 no boot).
3. Conferir nos logs de auditoria: `títulos processados`/`capítulos inseridos`
   batem com `sum(titles.chapters.size)` pré-migração e `chapters.count()`
   pós; nenhum `titles` retém `chapters`.
4. **Backup do banco antes** do deploy (Mongock não é transacional aqui).

Lado-código resolvido; resíduo só-infra documentado acima.

---

### DT-44: Funcionalidades de produto Core/Web resolvidas; layout semântico experimental aberto no gateway

**Resolvido no Core e Web em 2026-12-26:**
- **Armazenamento e upload binário de mídia**: `MediaStoragePort` + `S3MediaStorageAdapter`
  (`AWS SDK v2 S3`, MinIO nos composes dev/prod e configurável para AWS S3/Cloudflare R2 via
  `STORAGE_S3_*`, implementando também `NewsCoverStoragePort`) + `InMemoryMediaStorageAdapter`
  em `@Profile("test")`. Endpoint `POST /api/media/upload` com `MediaUploadValidator`
  (limites por escopo + MIME + *magic bytes* para `JPEG`/`PNG`/`WebP`/`AVIF`, bloqueando
  `SVG`/`HTML`/políglotas). No web, `ImageUploadField` integrado aos modais admin (obras,
  notícias, grupos, eventos), upload de avatar em `InformacoesTab` e gestão completa de
  páginas de capítulo (`POST/PATCH/DELETE /api/admin/chapters/{id}/pages`, `bulk-delete`,
  `reorder`).
- **Endpoints ausentes e reconexão de UI**: `GET /api/events/{id}/related` e
  `GET /api/groups/{id}/members/{memberId}` implementados e integrados em `Events`/
  `EventDetails` (mocks estáticos removidos de `eventsData.ts`) e no modal de membro em
  `GroupTabs`. Busca global cross-domain já entregue (`/api/search` e `/api/search/suggestions`).
- **Validação client-side padronizada (React Hook Form + Zod)**: migrados `ForgotPassword`,
  `ResetPassword`, `InformacoesTab`, `RedesTab`, `PublishWork`, `LegalContact`,
  `EventFormModal` e `ForumComposer`.

**Resíduo em aberto — gateway (2026-09-27):** layout semântico é extensão experimental,
separada do aceite atual de `MOB-FEAT-018`. V3 guarda metadados por job em BCNF,
com FK composta/cascade e PK suficiente; não cria tabela de texto/regiões nem
contador. Qualidade geral, geometria irregular, consumo pela tradução e ativação
operacional permanecem abertos. Ver [contrato e limites](../api/apps/translation-gateway/docs/ocr-evaluation/layout-experimental.md).
Layout `1.1` trata duplicatas quase idênticas com auditoria e mantém ambiguidades
reais; isso não aprova qualidade geral. Avaliação específica de onomatopeias fica
para escopo futuro, sem remover suas regiões do OCR.

---

### DT-48: Perfil — grafo social, atividades e resíduos administrativos

**Resolvido em 2026-12-26.** Todos os resíduos restantes do perfil e do grafo
social em Neo4j foram fechados:
- **Toggle administrativo de `verified`**: `PATCH /api/admin/users/{id}/verified`
  (`ToggleUserVerifiedUseCase` + botão e selo no painel admin `DashboardUserDetail`).
- **Cache Redis de contadores sociais**: `userSocialCounts` (TTL 5 min) em
  `SocialGraphNeo4jAdapter`, invalidado em follow, unfollow e limpeza de conta.
- **Reconciliação Postgres×Neo4j**: `Neo4jOrphanUserReconciler` adicionado ao
  `orphan-cleaner` (com guard anti-wipe e suporte em `docker-compose.prod.yml`).
- **Aba dedicada de grupos seguidos**: adicionada em `UserProfile.tsx` com chaves
  i18n completas em `pt-BR`, `en-US` e `es-ES`.

---

### DT-50: Unificação de comentários e lazy-load de threads profundas — **Lado-código resolvido (resta drop pós-deploy V33)**

**Resolvido no código em 2026-12-26:**
- **Paginação e lazy-load de threads profundas**: índice composto
  `(targetType, targetId, parentCommentId, createdAt)` via Mongock `V030`,
  `rootsOnly=true` + `replyCount` agregado em lote em
  `GET /api/comments/target/{targetType}/{targetId}`, endpoint dedicado de
  respostas filhas `GET /api/comments/{id}/replies` e paginação `GET /api/forum/{id}/replies`
  (limitando `GetForumTopicByIdUseCase` às 20 respostas iniciais).
- **Fórum reconectado ao backend e suíte MSW**: removidos os dados estáticos de
  `forumData.ts`; `Forum`, `ForumTopic`, `ForumComposer` e `CommentReplies`
  consomem as APIs reais, cobertos por `ForumTopic.test.tsx`,
  `ForumComposer.test.tsx`, `CommentReplies.test.tsx` e Playwright E2E.

**Resíduo só-deploy (rollback):** Flyway `V33__drop_forum_postgres_tables.sql` —
criar **somente** num deploy posterior, após confirmar o Mongo em produção (as
tabelas legadas do fórum no PostgreSQL permanecem intocadas como rollback até lá).

---

### DT-52: Escrita cross-DB atômica e junções canônicas de autores/editoras de título

**Resolvido em 2026-12-26.** Os campos texto `author`, `artist` e `publisher`
foram removidos de `Title` e dos contratos `CreateTitleRequest`/`UpdateTitleRequest`.
As junções relacionais `title_authors`, `title_publishers` e `store_titles` no
PostgreSQL tornaram-se a **única fonte canônica**, sincronizadas via outbox
transacional Mongo (`MongoOutboxStoreAdapter` na mesma `ClientSession` +
`TitleRelationalOutboxHandler`) com backfill idempotente pela Mongock `V029`.
Os campos legados de leitura nos DTOs públicos continuam derivados a partir das
junções via `TitleAssociationReader` em lote (sem N+1).

---

### DT-58: Portais e escala única `z-ui-*` em elementos flutuantes

**Resolvido em 2026-12-26.** `shared/ui/Tooltip.tsx` foi migrado para
`createPortal` (`useFloatingPortalContainer() ?? document.body`) com coordenadas
`fixed` calculadas via `getBoundingClientRect()`, reposicionamento em
`scroll`/`resize`, fechamento por `Escape` e `z-ui-tooltip`. A escala `@theme`
em `styles/index.css` foi completada (`z-ui-base`, `z-ui-raised`, `z-ui-sticky`,
`z-ui-overlay` até `z-ui-tooltip`) e todos os `z-index` numéricos ou classes
`z-10`..`z-50` fora do admin (incluindo `forum.css` e `reader.css`) foram
unificados nos tokens `--z-index-ui-*` / `z-ui-*`.

---

### DT-59: Notas operacionais do refresh token endurecido (2026-07-10)

Contexto: sessão expirando silenciosamente no web → implementado refresh
rotation server-side (tabela `refresh_tokens` V40, reuso ⇒ revoga família),
`POST /api/auth/logout`, cookie httpOnly p/ web (body preservado p/ mobile),
interceptor web com fila + `authExpired`. Ver `docs/architecture.md` (Key
Patterns → Refresh token rotation). Notas a acompanhar:

- **Deploy invalida sessões antigas (one-shot)**: refresh tokens emitidos
  antes do deploy não existem na tabela ⇒ primeiro refresh retorna 401 ⇒
  um re-login por usuário (web e mobile). Comunicar no release.
- **SameSite=Strict pressupõe API same-site**: se produção servir a API em
  outro *registrable domain* que o front, o cookie precisa virar
  `SameSite=None; Secure` (ver `RefreshTokenCookieFactory`). Registrar no
  plano de deploy.
- **Suíte `testcontainers` local**: `mongo:8.0` não sobe em Docker com
  kernel Linux ≥ 6.19 (SERVER-121912) — falha ambiental pré-existente em
  macs recentes; rodar `mvn test -Dtest.excludedGroups=testcontainers`
  localmente e deixar o E2E (`AuthSecurityIntegrationTest`, incl. rotação/
  reuso/logout/cookie) para o CI.

**Prioridade:** Baixa (notas operacionais; nenhuma ação de código pendente).

---

### DT-67: Coordenação semântica de analytics entre abas e offline

**Contexto.** A primeira rodada de analytics persiste eventos em IndexedDB,
coordena flush com `BroadcastChannel` e garante idempotência por `eventId`. Ainda
não existe lease compartilhado nem deadline persistido de sessão para deduplicar
semanticamente abas concorrentes ou inferir abandono depois da janela offline.
Origem completa de navegação, filtros estruturados e transições de capítulo também
dependem desse coordenador; inferi-los de mount/unmount criaria falsos positivos.

**Tratamento futuro:** criar uma máquina de sessão versionada em IndexedDB com
lease/heartbeat entre abas, deadline de abandono e intenção de navegação tipada.
Testar crash, reload, retorno online e duas abas com relógio determinístico.

**Prioridade:** Média. **Complexidade:** M. **Risco:** Médio (qualidade analítica).

---

### DT-69: Publicação RabbitMQ atômica via Transactional Outbox Dual-DB

**Resolvido em 2026-12-26.** Implementado outbox transacional nos dois bancos
proprietários das mutações:
- **PostgreSQL (`V54__create_outbox_events.sql`)**: `PostgresOutboxStoreAdapter`
  persiste na mesma transação JPA (`BEFORE_COMMIT` em `BehaviorEventListener`) e
  faz claim concorrente com `FOR UPDATE SKIP LOCKED`.
- **MongoDB (Mongock `V029`)**: `MongoOutboxStoreAdapter` grava na mesma
  `ClientSession` transacional do replica set e faz claim atômico via
  `findAndModify`.
- **Relay**: `OutboxRelayService` publica no RabbitMQ com *publisher confirms*
  síncronos (`RabbitBrokerTransport`), retry com backoff exponencial, estado
  `FAILED` após limite de tentativas e limpeza periódica de eventos `PUBLISHED`.

---

### DT-70: Access tokens emitidos não têm revogação imediata

**Resolvido em 2026-12-06.** A geração de acesso faz parte do JWT e é comparada
com `users.access_token_generation` pelo filtro. Banimento, desativação,
redefinição de senha e mudança de papel trocam a geração na transação da ação.
A consulta é feita pela chave primária em cada instância.

A migração V52 inicializa contas existentes. Access tokens emitidos antes da
mudança precisam ser renovados. Sessões de refresh seguem as regras anteriores,
inclusive revogação de todas as sessões em reset ou exclusão.

---

### DT-71: Exportação de dados pessoais em streaming JSON paginado

**Resolvido em 2026-12-26.** `ExportUserDataUseCase` e `UserDataExportController`
(`GET /api/users/me/data-export`) transmitem o JSON incrementalmente via
`StreamingResponseBody` e `Jackson JsonGenerator`, consumindo fatias (`Slice`) de
500 registros nos repositórios PostgreSQL e cursor keyset `(occurredAt, _id)` no
MongoDB (`behavior_events`). Cada fatia PostgreSQL roda em uma transação `readOnly`
curta e isolada (`TransactionOperations`), mantendo zero conexões/transações JPA
abertas durante leituras no MongoDB ou escrita HTTP.

---

### DT-72: Filtro de conteúdo adulto da biblioteca paginado em SQL

**Resolvido em 2026-12-26.** A migration `V55__create_title_visibility_flags_and_library_indexes.sql`
criou a projeção `title_visibility_flags (title_id PRIMARY KEY, adult, updated_at)`
e índices compostos em `user_libraries`. No modo `HIDE`, `LibraryJpaRepository`
filtra e pagina diretamente no PostgreSQL via `LEFT JOIN title_visibility_flags`
(`COALESCE(f.adult, false) = false`) em no máximo 2 queries SQL (`SELECT` +
`COUNT`), mantendo `totalElements` exato sem N+1. A projeção é sincronizada via
outbox Mongo e reconciliada diariamente pelo `orphan-cleaner`.

---

### DT-73: Exclusão mútua do trending vale apenas dentro de uma JVM

**Resolvido em 2026-12-06.** O serviço usa advisory lock transacional no
PostgreSQL durante a leitura de sinais e substituição do snapshot no MongoDB.
O gatilho agendado e o manual compartilham o mesmo caminho. O teste com
PostgreSQL real verifica a exclusão entre conexões e a liberação após rollback.

---

### DT-74: Default de analytics comportamental depende de decisão de consentimento

**Contexto comprovado (auditoria de 2026-07-19).** Novos perfis recebem
`behaviorAnalyticsEnabled=true`, enquanto `DO_NOT_TRACK` continua prevalecendo e
limpa dados rastreados. A implementação é coerente tecnicamente, mas habilitar coleta
por default é uma decisão de produto, base legal e jurisdição; não deve ser definida
implicitamente pelo código.

**Tratamento futuro.** Produto/jurídico deve registrar se a base é opt-in, opt-out ou
interesse legítimo por região. Derivar o default e o onboarding dessa decisão, manter
prova/versionamento do consentimento quando necessário e alinhar política de
privacidade, retenção e exportação. Até a decisão, evitar descrever o comportamento
como consentimento explícito.

**Critério de aceite:** decisão registrada, textos legais/locales alinhados, default
testado por região e trilha auditável quando a base exigir consentimento.

**Prioridade:** Alta antes de produção. **Complexidade:** depende de produto/legal.
**Risco:** Alto regulatório.

---

### DT-76: Renderização híbrida de tradução — **Urgente/P1**

**Estado:** aberto, registrado em 2026-10-18 por solicitação de Ruan. A MOB-FEAT-020 está em verificação. Esta dívida acompanha a comparação de
alternativas de composição e a caracterização do custo e da qualidade.

**Objetivo:** investigar OCR/tradução remotos com composição visual leve no
aparelho: instruções de cobertura/texto para fundos simples e, se a medição
justificar, pequenos patches produzidos no servidor para regiões complexas.
Não exigir inpainting no cliente nem presumir que overlay elimina o decode
da página. Benefício de custo, memória e rede ainda não foi medido.

Fonte detalhada: [alternativas e roteiro de comparação](../api/apps/translation-gateway/docs/architecture/hybrid-rendering-options-2026-10-18.md).
O documento diferencia fatos existentes, alternativas e hipóteses; não reabre
nem altera a auditoria de performance mobile DT-75.

**Conclusão:** revisão arquitetural/SDD de 020/021 e protótipo comparativo com
orçamentos definidos previamente, qualidade e consumo aceitáveis nos dois lados.
Não equivale a concluir a 020, liberar uploads ou autorizar novas chamadas pagas.

---

### DT-77: Cotas e preço de tradução nas assinaturas — **Bloqueia cobrança comercial**

**Estado:** aberto, registrado em 2026-11-10. Implementar a franquia por
assinatura com aplicação no gateway e exibição do saldo, benefícios e valores
na web, no Android e no iOS. Separar a franquia dos limites de infraestrutura
e do orçamento temporário de teste.

**Critério de aceite:** validar compra e renovação por canal, impedir consumo
duplicado e reconciliar o saldo de falhas. Aprovar franquia e preço com custos
medidos, taxas e impostos por canal, usando cenários a custo e de margem baixa,
média e alta. Mostrar valor e franquia antes da compra. Ver
[requisitos e modelo de precificação](translation-subscription-quotas.md).

---

### DT-78: Qualidade visual da tradução — Fase 2 da auditoria Ubunchu! (2026-11-14)

**Estado:** Fase 1 feita (preservar original em overflow, teto de fonte por
mediana, termos protegidos/`translate="no"`, textos só-literais sem tradução,
`quality` no manifesto, piso de fonte 0,75× a mediana via expansão para o fundo
liso do balão, limpeza do halo JPEG em volta do texto, máscara do balão — arte/SFX fora do
balão intactos —, original preservado para texto sobre arte ou tradução idêntica, sem quebra no
meio da palavra, `text_free` do ONNX no layout `1.2` em sombra, `quality` no `ReadyResult` com
V10 e selo "revisar" no `gateway-tester`, releitura do OCR por confiança em mosaico com votação
apoiada em dicionário, inpainting LaMa de falas sobre arte no render local, piso de fonte pelo glifo de
origem CJK, recuperação de texto não lido ou lido pela metade pelas caixas do detector, falas CJK
juntadas pelo mesmo balão, fragmentos de balões vizinhos traduzidos juntos, retícula pelo LaMa, legenda
em japonês/chinês reconhecida, inpainting nos modos isolado/nativo com o modelo no pai, regressão visual por fala
(sintética + páginas reais locais), letreiros-frase em Noto Sans Black inclinada).
Manifesto de render `1.1` (2026-11-15): `kept` separa o original mantido de propósito (texto desenhado) do que
não coube, e só este conta como `TEXT_NOT_RENDERED`; render isolado também espera a vez do slot exclusivo.
Limites conhecidos: dois textos no mesmo balão (fala + aparte manuscrito) dividem o espaço e saem
menores; letra à mão que encosta na borda do balão fica (「がま」, pág. 03 — apagar tinta ligada à borda
apagaria o contorno); retícula sem página real de validação nas amostras; fim de letreiro que nem OCR nem
detector leem (「上手くいく」, pág. 03) fica no original. Pendente:

- **Inpainting real** (feito: fringe de 4 px para glifos que vazam do polígono; preenchimento que segue
  degradê, 2026-11-15; falta fundo texturizado).
- **Agrupamento por balão ONNX** avaliado (48 páginas en/ja), texto vertical CJK agrupado, classes
  e balões chegam ao render, modelo provisionado (Dockerfile com SHA fixado + Terraform `layout_mode`,
  worker 2 GiB), `grouping` padrão no Terraform (validate/fmt verdes).
- **SFX/texto livre**: texto livre preservado fica no idioma original (falta tipografia
  estilizada ou inpainting real); letreiros à mão sobre fundo liso viram fonte comum pequena.
- **Comparação com a edição original** (Ubunchu! ep. 01, Hiroshi Seo) e regressão visual.
- **Camada de linguagem opcional** (2026-11-15): Gemini no Vertex AI (`us`) revisa leitura do OCR e
  tradução com o contexto da página, só texto; desligada por padrão (`translation_refine_mode`),
  fallback para o Google em qualquer erro, aceitação por região, `languageModelLocation` no disclosure.
  **Validada no Vertex real em 2026-11-15** (12 páginas, `gemini-3.8-flash` em `us`; o `gemini-2.5-flash` não é
  acessível para projetos novos e deixou de ser o padrão): corrige "IS"→"15" e erros de contexto; onomatopeia deixada
  como desenho pelo Google não é mais trocada pelo modelo. Disclosure `2026-11-15.v1` + Política de Privacidade
  v1.1 (cita a camada) preparadas e exigidas pelo gateway/Terraform com o refino ligado; `translation_refine_mode =
  "gemini"` no exemplo de tfvars. Falta: revisão jurídica e deploy da política v1.1, aprovar a versão no tfvars e
  ligar OCR/tradução do worker no Terraform — ver `api/apps/translation-gateway/docs/architecture/language-layer.md`.

Fonte: auditoria visual das 12 páginas pt-BR (relatório anexado na conversa de 2026-11-14).


---

### DT-79: Evidências e gates de verificação da tradução e do mobile

**Estado:** os 18 checksums divergentes foram arquivados nos reviews e o gate
SDD passou com a [revalidação automatizada da revisão integrada](../mobile/docs/active/mobile-automation-2026-12-06.md).
As verificações manuais abertas continuam registradas nas specs correspondentes.

**Gateway:** o teste verifica que o Flyway não deixa migrações pendentes, que
os recibos não ganham colunas de conteúdo e que a V15 remove a tabela de termos.
Os testes de concorrência usam uma espera curta pela vaga. O prazo de
produção continua coberto pelo comportamento do supervisor.

**Critério de aceite restante:** executar as verificações físicas e resolver as
divergências de contrato registradas nos drift audits.

A auditoria também encontrou divergências de contrato com evidência própria:

- [MOB-FEAT-037](../mobile/docs/specs/features/MOB-FEAT-037-switch-row-content-layout/drift-audit.md). Confirmações: a área interativa atual difere do AC-003 original.
- [MOB-FEAT-045](../mobile/docs/specs/features/MOB-FEAT-045-validation-gallery-redesign/drift-audit.md). Validação de mídia: a tela atual mostra só os problemas e permite remover itens inválidos.
- [MOB-FEAT-020](../mobile/docs/specs/features/MOB-FEAT-020-visual-translation-rendering/drift-audit.md). Renderização: preservar a distinção entre tarefas históricas e provas físicas pendentes.
