# Frontend — `web/`

Workspace pnpm com três aplicações React e ferramentas de desenvolvimento.

## Estrutura

```text
web/
├── apps/
│   ├── toonlira/           # 🎯 aplicação principal (React + Vite + FSD)
│   ├── landing-page/       # 🚀 landing page (React + Vite)
│   └── gateway-tester/     # 🧪 tester do Translation Gateway
├── tools/
│   └── scripts/            # 🛠️ utilitários (auditoria i18n, etc)
├── package.json
└── pnpm-workspace.yaml
```

## Requisitos

- Node.js 20.19+ na linha 20, 22.13+ na linha 22, ou 24+, conforme os intervalos
  declarados por dependências travadas de teste como `jsdom`.
- pnpm 9 ou superior, conforme `engines` no [manifesto do workspace](package.json).
  Use uma versão capaz de ler o [lockfile](pnpm-lock.yaml) com `--frozen-lockfile`.

## Instalação e execução

```bash
cd web
pnpm install

# Executar por aplicação (via scripts do workspace)
pnpm dev:app           # Toonlira: http://localhost:5173
pnpm dev:landing       # Landing: http://localhost:5174
pnpm dev:gateway       # Gateway Tester: http://localhost:5175

# Ou diretamente com filtro
pnpm --filter toonlira dev
pnpm --filter landing-page dev
pnpm --filter gateway-tester dev
```

**Encaminhamento de API durante desenvolvimento:**
- `toonlira` e `landing-page`: `/api` → `http://localhost:8080` (Core API)
- `gateway-tester`: `/api` → `http://localhost:8084` (Translation Gateway v2).
  Use `GATEWAY_TESTER_TARGET` para apontar o proxy a outro endereço.

## Comandos do workspace

```bash
pnpm build:app          # aplicação principal
pnpm build:landing      # landing page
pnpm build:gateway      # tester de tradução
pnpm test:app           # testes do toonlira
pnpm test:landing       # testes da landing page
pnpm test:gateway       # testes do tester

pnpm i18n:clean         # relatório dry-run das duas aplicações
pnpm i18n:clean:app:write
pnpm i18n:clean:landing:write
```

A auditoria de i18n executa TypeScript diretamente pelo Node. Use Node 22.18+
na linha 22 ou Node 24+ para os comandos `i18n:clean*`.

Os comandos `*:write` removem chaves consideradas órfãs e criam backup. Revise o
relatório e o diff antes de utilizá-los.

No ambiente de sandbox do projeto, execute a suíte principal explicitamente
com forks:

```bash
pnpm --filter toonlira exec vitest run --pool=forks
```

`pnpm build` compila os três apps do workspace.

## Aplicações

### Toonlira

Aplicação principal com Feature-Sliced Design, roteamento, autenticação,
catálogo, leitor e áreas de comunidade/administração.

Consulte [`toonlira/README.md`](apps/toonlira/README.md) para variáveis,
estrutura, execução e gates.

### Landing page

Aplicação de página única com estrutura própria baseada em seções. Não adota o
FSD completo da aplicação principal.

Consulte [`landing-page/README.md`](apps/landing-page/README.md).

### Gateway Tester

Ferramenta de desenvolvimento para testar lotes e revisar qualidade da tradução no contrato v2.
Consulte o [README do tester](apps/gateway-tester/README.md).

## Independência dos apps

Cada app em `apps/` é autocontido: não há pacotes compartilhados no
workspace. Brand (`shared/config/brand.generated.ts`), ícones (`public/`) e
tsconfig vivem dentro de cada app, o que facilita extrair qualquer um deles do
monorepo. `../scripts/brand/brand.mjs` gera os arquivos de brand em cada app.

Diretórios locais de design/handoff ignorados pelo Git não são dependências de
runtime e não devem ser importados pelo código.

## Convenções

- O app principal segue as regras de
  [`../docs/source-layout.md`](../docs/source-layout.md).
- Textos visíveis devem usar i18n.
- Labels persistidas de negócio vêm da API, não dos JSONs de UI.
- Não executar `format` ou `--fix` de forma indiscriminada em arquivos
  existentes; combine o estilo dos arquivos vizinhos.
- O lint FSD e o typecheck são os gates estruturais do app principal.

[Voltar ao README principal](../README.md)
