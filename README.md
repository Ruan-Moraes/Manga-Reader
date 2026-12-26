# Toonlira

Plataforma para leitura de mangás, manhwas e manhuas, com catálogo, leitor,
biblioteca, avaliações, notícias, grupos, fórum, eventos, assinaturas e loja.

O monorepo reúne a API Core, três jobs auxiliares, o gateway de tradução,
três apps web e o aplicativo mobile em Expo.

## Arquitetura

- **Backend:** Clean Architecture em quatro camadas, com ports and adapters.
- **Persistência:** PostgreSQL para dados relacionais, MongoDB para catálogo e
  conteúdo, Neo4j para o grafo social e Redis para cache.
- **Mensageria:** RabbitMQ integra a API principal e projeções assíncronas.
- **Web e mobile:** organização modular inspirada em Feature-Sliced Design
  (FSD); a landing page usa uma estrutura simplificada própria.

Visão detalhada: [`docs/architecture.md`](docs/architecture.md).

## Estrutura do repositório

```text
Toonlira/
├── api/
│   ├── apps/
│   │   ├── core/                     # API principal — porta 8080
│   │   ├── jobs/
│   │   │   ├── rating-aggregator/    # Agregados de avaliações — porta 8081
│   │   │   ├── orphan-cleaner/       # Reconciliação e limpeza — porta 8082
│   │   │   └── trending-aggregator/  # Rankings de tendência — porta 8083
│   │   └── translation-gateway/      # Gateway privado mobile — porta 8084 (em construção)
│   ├── libs/testing-support/          # Utilitários internos de testes
│   └── docker-compose.prod.yml       # Base da stack de produção
├── web/
│   ├── apps/
│   │   ├── toonlira/                 # Aplicação React principal
│   │   ├── landing-page/             # Landing page
│   │   └── gateway-tester/           # Interface de desenvolvimento da tradução
│   └── tools/scripts/                # Ferramentas do workspace
├── mobile/                           # React Native + Expo
└── docs/                             # Guias normativos e documentos de apoio
```

Documentação por área:

- [Backend](api/README.md)
- [Gateway de tradução e teste local](api/apps/translation-gateway/README.md#configuração-e-execução)
- [Workspace web](web/README.md)
- [Aplicativo mobile](mobile/README.md)
- [Índice completo da documentação](docs/README.md)

## Pré-requisitos

| Ferramenta              | Uso                                              |
| ----------------------- | ------------------------------------------------ |
| Java 25 LTS             | Todos os serviços backend e o worker de tradução |
| Docker e Docker Compose | Bancos, mensageria, cache e testes de integração |
| Node.js e pnpm           | Versões no [workspace web](web/README.md#requisitos) e no [mobile](mobile/README.md) |
| Maven Wrapper           | Reactor backend em [api/](api/)                  |

## Configuração inicial

### Backend

O profile padrão conecta-se à infraestrutura definida em
`api/apps/core/docker-compose.yml`. O Spring Boot gerencia esse Compose durante a
execução local.

```bash
cd api
./mvnw -pl apps/core -am test-compile spring-boot:run
```

Para carregar os dados de demonstração, ative explicitamente o profile `dev`:

```bash
./mvnw -pl apps/core -am test-compile spring-boot:run -Dspring-boot.run.profiles=dev
```

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui`
- OpenAPI JSON: `http://localhost:8080/api-docs`

Configuração, profiles e variáveis: [`api/apps/core/README.md`](api/apps/core/README.md).

### Web

```bash
cd web
pnpm install
pnpm dev:app       # aplicação principal em http://localhost:5173
pnpm dev:landing   # landing page em http://localhost:5174
```

Durante o desenvolvimento, as duas aplicações encaminham `/api` para
`http://localhost:8080`.

### Mobile

```bash
cd mobile
pnpm install
pnpm dev
```

Em dispositivo físico, configure `EXPO_PUBLIC_API_URL` com um endereço da API
acessível pelo dispositivo. Consulte [`mobile/README.md`](mobile/README.md).

## Testes e verificações

Quem usa IntelliJ IDEA também pode executar os mesmos comandos pelas
[configurações compartilhadas](.run/README.md), organizadas em `Backend / Tests`,
`Frontend / Tests` e `Mobile / Tests`.

### API principal

```bash
cd api
./mvnw -pl apps/core -am test                                      # suíte completa; requer Docker
./mvnw -pl apps/core -am test -Dtest.excludedGroups=testcontainers # suíte sem grupos de containers
```

### Web

```bash
cd web/apps/toonlira
npx tsc -b
npm run lint:fsd
npx vitest run --pool=forks

cd ../landing-page
npx vitest run
```

### Mobile

```bash
cd mobile
pnpm check
```

As convenções e limitações conhecidas estão em
[`docs/testing.md`](docs/testing.md). Resultados de uma execução são evidência
pontual e não são mantidos como contagens fixas neste README.

## Produção

`api/docker-compose.prod.yml` é uma base para a stack backend, não uma receita
de produção pronta. Segurança de rede, autenticação dos bancos, replica set do
MongoDB, secrets, TLS, observabilidade, backups e CI/CD precisam ser definidos
para o ambiente de destino.

Consulte [`docs/deployment-plan.md`](docs/deployment-plan.md) e as pendências em
[`docs/tech-debt.md`](docs/tech-debt.md).

## Documentação

- [Por onde retomar o Toonlira — diagnóstico e plano de execução](relatorios/README.md)

Os guias em `docs/` são normativos. Antes de modificar uma área, consulte o
[índice da documentação](docs/README.md) e o README do módulo correspondente.

Relatórios e evidências anteriores ficam no [arquivo de auditorias](docs/audits/README.md)
e no [histórico de tradução](docs/history/README.md).

---

Projeto pessoal de estudo — Ruan.
