# Configurações compartilhadas do IntelliJ IDEA

As configurações desta pasta aparecem em **Run | Edit Configurations** e são
versionadas para todo o time. Elas usam os comandos e diretórios de trabalho
documentados nos READMEs de cada módulo.

## Grupos

- `Backend`: API Core e Translation Gateway.
- `Backend / Jobs`: os três jobs auxiliares.
- `Backend / Tests`: reactor completo, Core (com e sem Testcontainers), jobs e
  Translation Gateway.
- `Frontend`: servidores Vite das aplicações (Toonlira, Landing, Gateway Tester).
- `Frontend / Tests`: todas as suítes web, execuções focadas, watch e coverage.
- `Mobile`: Expo Dev, Android, iOS e Web.
- `Mobile / Tests`: Jest em CI/watch, integridade das specs e o gate completo.
- `Gateway v2 + Tester (local)`: inicia `Translation Gateway (8084)` com os perfis
  `local,volatile` e abre o servidor do `Gateway Tester Dev (5175)`. Use o
  [PostgreSQL e a configuração descritos no README do gateway](../api/apps/translation-gateway/README.md#configuração-e-execução).
  O processamento vem desativado nessa configuração.
- Para traduzir com Google Vision e Cloud Translation, rode o launcher da v2
  no Linux e use `Gateway Tester Dev (5175)` com o proxy apontado para esse runtime.
  Os atalhos do fluxo v1 estão no [arquivo histórico do gateway](../api/apps/translation-gateway/docs/legacy/intellij-v1/README.md).

Os nomes com `/` representam a hierarquia lógica pedida. O IntelliJ persiste
somente um nome de pasta por configuração compartilhada, portanto esses grupos
aparecem como pastas irmãs na lista de configurações.

## Pré-requisitos

API Core e os três jobs executam `-am test-compile spring-boot:run`, compilando
`testing-support` no reactor. Não é necessário instalar módulos internos
manualmente antes do primeiro Run. O agregador e a biblioteca não iniciam como
aplicações. O Translation Gateway mantém seu fluxo independente.

- Backend: Java 25 e Docker para as suítes que usam Testcontainers.
- Web/mobile: Node.js e pnpm; dependências previamente instaladas.
- Mobile Android/iOS: toolchains nativas e emulador/simulador disponíveis.

`Backend Tests - Core without Testcontainers` é a alternativa rápida quando o
Docker não estiver disponível. `Mobile Tests - Full Check` é o gate normativo do
aplicativo e inclui specs, TypeScript, lint, FSD, formato e Jest.
