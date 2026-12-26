# Aplicação web — `web/apps/toonlira`

SPA principal do Toonlira, construída com React 19, TypeScript, Vite e
Tailwind CSS. Consome a API em `api/apps/core` e organiza o código com
Feature-Sliced Design.

## Funcionalidades

- autenticação e sessão com refresh token;
- catálogo, busca, detalhes e leitura de capítulos;
- biblioteca, avaliações e comentários;
- notícias, fórum, grupos, eventos e perfis;
- configurações de usuário e internacionalização;
- painéis administrativos.

O gerenciamento de capítulos administrativos usa os gateways HTTP
[descritos no guia de arquitetura](../../../docs/architecture.md#capítulos-admin--ports--gateways-http),
com upload binário de páginas, capas e avatares via `POST /api/media/upload`
(`MediaStoragePort` compatível com S3/R2/MinIO).

## Documentos legais

O aplicativo web publica os [Termos de Uso](https://toonlira-rm.web.app/legal/terms)
e a [Política de Privacidade](https://toonlira-rm.web.app/legal/privacy) nas rotas
públicas do target `app` do Firebase Hosting. As páginas usam os arquivos
`legal.json` dos três idiomas.

Para publicar o build revisado, execute `pnpm build:app` em `web/` e depois
`firebase deploy --project toonlira-rm --only hosting:app` na raiz do
monorepo. Confira a versão e o conteúdo de ambos os documentos em produção
antes de aplicar a nova configuração do disclosure no gateway.

## Estrutura

```text
src/
├── app/       # roteamento e composição global
├── pages/     # páginas por rota
├── widgets/   # blocos compostos
├── features/  # ações do usuário
├── entities/  # modelos e UI de domínio
├── shared/    # infraestrutura e componentes reutilizáveis
├── i18n/      # configuração e locales
├── styles/    # estilos globais
└── test/      # utilitários e setup de teste
```

Regras de dependência, barrels e segmentos:
[`source-layout.md`](../../../docs/source-layout.md).

## Requisitos e instalação

Execute a partir da raiz do workspace:

```bash
cd web
pnpm install
```

## Configuração

Crie `.env.local` em `web/apps/toonlira` somente quando precisar sobrescrever os
defaults. Referência: [`.env.example`](.env.example).

| Variável | Uso | Padrão |
|---|---|---|
| `VITE_API_BASE_URL` | URL base da API | vazio em desenvolvimento, usando o proxy `/api` |
| `VITE_BASE_URL` | base de roteamento e assets | `/` quando ausente. O exemplo usa `/Toonlira` para deploy em subdiretório. |

O servidor Vite encaminha `/api` para `http://localhost:8080`.

## Execução e build

```bash
# Na raiz web/
pnpm --filter toonlira dev
pnpm --filter toonlira build
pnpm --filter toonlira preview
```

O desenvolvimento usa `http://localhost:5173`. O build é escrito em `dist/`.

## Gates

Execute dentro de `web/apps/toonlira`:

```bash
npx tsc -b
npm run lint:fsd
npx vitest run --pool=forks
npx playwright test
```

- `tsc -b` é o typecheck correto; `tsc --noEmit` no `tsconfig.json` raiz não
  percorre os projetos referenciados.
- `lint:fsd` valida os limites entre camadas.
- `--pool=forks` é obrigatório no sandbox usado pelo projeto.
- `npx playwright test` (`pnpm --filter toonlira test:e2e`) executa os fluxos críticos E2E em Chromium real.
- `npm run lint` verifica regras de código sem reformatar JSX; não use `--fix`
  para reformatar o repositório inteiro.

Outros comandos:

```bash
npm run test:watch
npm run test:coverage
npm run test:e2e
```

## Integração com a API

O cliente Axios central:

- envia `Accept-Language` conforme a UI;
- mantém o access token em memória;
- usa cookie `HttpOnly` para refresh no navegador;
- faz refresh single-flight ao receber `401`;
- entrega o estado de sessão ao `AuthProvider`.

Respostas simples usam `ApiResponse<T>` e listagens usam
`ApiResponse<PageResponse<T>>`. Consulte o
[`README da API`](../../../api/apps/core/README.md) e o Swagger para contratos
específicos.

## Internacionalização

A UI possui três idiomas: `pt-BR`, `en-US` e `es-ES`. Regras para namespaces,
chaves, idiomas de conteúdo e labels de domínio:

- [`src/i18n/locales/README.md`](src/i18n/locales/README.md)
- [`i18n-guide.md`](../../../docs/i18n-guide.md)

## Links relacionados

- [Workspace web](../../README.md)
- [Landing page](../landing-page/README.md)
- [Testes](../../../docs/testing.md)
- [Clean code](../../../docs/clean-code.md)
- [README principal](../../../README.md)
