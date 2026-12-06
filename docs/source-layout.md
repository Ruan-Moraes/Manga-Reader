# Source Layout

Estrutura de pastas do backend e do frontend FSD. Para as camadas lógicas
em Expo Router, consulte o [contrato mobile](../mobile/AGENTS.md).

```
api/apps/core/src/main/java/com/toonlira/
├── domain/{domain}/entity/            # Entities e VOs
├── application/{domain}/usecase/      # Use cases
├── application/{domain}/port/         # Port interfaces (in/out)
├── infrastructure/persistence/        # postgres/adapter/, mongo/adapter/
├── infrastructure/security/           # JWT, SecurityConfig, RateLimit
├── presentation/{domain}/controller/  # REST endpoints
├── presentation/{domain}/dto/         # Request/Response DTOs
├── presentation/{domain}/mapper/      # MapStruct mappers
└── shared/                            # Cross-cutting: configs, exceptions, constants

web/apps/toonlira/src/
├── app/      # Router config + route guards (@app) — FSD app layer
├── pages/    # Route-level pages, 1 slice por rota (@pages) — FSD pages layer
├── widgets/  # Blocos compostos: header/, footer/, mobile-tab-bar/,
│             #   admin-panel/, layouts/ (shells) (@widgets) — FSD widgets layer
├── features/ # Interações/verbos: auth, admin, library, comment, search-catalog, … (@features)
├── entities/ # Modelos de domínio/nouns: user, manga, news, … (@entities)
├── shared/   # Reusable components, HTTP client, types (@shared, @ui)
└── styles/   # Global CSS + Tailwind
```

**Segmentos (FSD canônico)** — slices de `pages/widgets/features/entities` organizam
o código em segmentos canônicos: `ui/` (componentes), `api/` (chamadas de serviço),
`model/` (hooks, tipos, contexts, state), `lib/` (utils), `config/` (constantes).
`shared/` mantém nomes próprios por caminho de segmento (`@shared/service`, `@shared/component`, `@ui`).

**Arquitetura da aplicação web principal — Feature-Sliced Design**

Camadas FSD com import unidirecional (camada superior importa inferior, nunca o contrário):
`app → pages → widgets → features → entities → shared`. Aliases: `@app`, `@pages`, `@widgets`, `@features`, `@entities`, `@shared`, `@ui`.

- **app**: roteamento, providers globais e composição de inicialização em
  conjunto com `main.tsx`.
- **features vs entities — regra para não errar a classificação**:
    - **entity = substantivo / modelo.** O que a app *é*. Contém: tipos (`model`),
      acesso a dados (`api`) e **exibição "burra"** do conceito (cards/átomos que só
      recebem props/callbacks). Ex.: `user`, `manga`, `review`, `comment` (o
      comentário em si: types, service, `CommentUser`/`CommentContent`).
    - **feature = verbo / ação.** O que o usuário *faz* — uma interação completa que
      entrega valor; orquestra entities + UI da ação. Ex.: `auth` (logar), `library`
      (salvar), `comment` (compor/editar/responder/reagir: `CommentInput`,
      `CommentsList`, modais, hooks de CRUD/reactions/editor).
    - **Teste rápido**: o slice **é** algo (entity) ou **faz** algo (feature)?
    - **Regra dura**: feature pode importar entity; **entity NUNCA importa feature**
      (validado pelo steiger). Entity↔entity só via cross-import `@x` (ex.:
      `@entities/user/@x/comment`).
    - **Slice misto → dividir**, não mover inteiro: átomos de exibição + dados ficam
      na entity; input/modais/reactions/editor viram feature. **Ex. canônico**:
      `comment` foi dividido em `entities/comment` (modelo+exibição) + `features/comment`
      (interações). Nomes de slice podem coexistir nas duas camadas.
    - Hooks que combinam dados de uma entity com `useAuth` ou estado da UI
      ficam na página ou no widget que os consome.
    - Consulte `src/entities/` e `src/features/` para a lista atual (ex.: entities
      `user`, `manga`, `chapter`, `review`, `comment`, `news`, `event`, `group`,
      `store`, `forum`; features `auth`, `library`, `admin`, `contact`, `comment`,
      `search-catalog`).
- **pages / widgets / features / entities**: cada slice expõe public API via `index.ts` (barrel). **Importar sempre da raiz do slice** (`@pages/home`, `@widgets/header`, `@features/auth`, `@entities/user`), nunca de arquivos internos — exceto `import()` dinâmico do router/`main.tsx` (code-splitting por página).
- **widgets**: slices coesos por bloco de UI. `layouts/` contém os shells de rota (RootLayout, ChapterLayout, PageShell) — esses compõem `@widgets/header|footer|mobile-tab-bar` (desvio pragmático widget→widget, permitido na config do steiger).

**Boundary lint**: em `web/`, rode `pnpm --filter toonlira lint:fsd`. A
[configuração do Steiger](../web/apps/toonlira/steiger.config.ts) documenta
as exceções mantidas para `shared/` e composições específicas de layout e design.
O [verificador de API pública](../web/tools/scripts/check-fsd-public-imports.mjs)
também inspeciona imports estáticos e reexports entre slices.
