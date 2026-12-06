# Plano de implantação do Toonlira

Este plano descreve a preparação para publicar a API Core e as aplicações
web. A topologia, a operação em produção e o pipeline de entrega continuam
em planejamento. O gateway de tradução tem um
[runbook independente](../api/apps/translation-gateway/README.md) e segue
os [gates de verificação mobile](../mobile/docs/specs/registry.md).

## Configuração do backend

- Use a [configuração do Core](../api/apps/core/README.md) e o
  [profile prod](../api/apps/core/src/main/resources/application-prod.yml)
  para consultar variáveis, defaults e integrações.
- O [Compose de referência](../api/docker-compose.prod.yml) inclui API Core,
  três jobs, PostgreSQL, MongoDB, Redis, RabbitMQ e Neo4j. Cada job tem seu
  token administrativo próprio. MongoDB usa replica set para as operações
  que exigem transação.
- Forneça as credenciais pelo mecanismo de secrets do ambiente. Confira
  autenticação dos bancos, isolamento da rede entre serviços, backups e
  teste de restauração antes de expor o ambiente.
- Escolha a topologia depois de confirmar suporte a MongoDB e replica set,
  conexões RabbitMQ, Redis e Neo4j. Uma troca de broker ou de banco compatível
  por protocolo exige validação específica.

## Build e checks do backend

Execute na raiz do repositório:

```bash
cd api
./mvnw test
./mvnw -pl apps/core -am package -DskipTests
docker build -f apps/core/Dockerfile -t toonlira-api:local .
docker compose -f docker-compose.prod.yml config --quiet
```

O [Dockerfile do Core](../api/apps/core/Dockerfile) usa Java 25 no build e
no runtime e define o healthcheck em `/actuator/health`. O comando `config`
valida a definição do Compose. O readiness dos serviços e a presença dos
secrets precisam ser conferidos no ambiente de destino.

### Migrations

Antes de uma release com alterações Flyway, valide a cadeia e os checksums
em um clone não produtivo do banco de destino. Verifique colisões de versão,
migrations aplicadas ausentes no classpath e compatibilidade de rollback
operacional. Uma divergência de checksum em migration aplicada impede o
avanço até a causa ser investigada. Para mudanças em MongoDB, valide também
a cadeia Mongock e os índices relevantes.

- [Migrations Flyway do Core](../api/apps/core/src/main/resources/db/migration)
- [Teste PostgreSQL da migration de qualidade do leitor](../api/apps/core/src/test/java/com/toonlira/infrastructure/persistence/postgres/ReaderQualityMigrationPostgresTest.java)
- [Teste da cadeia Flyway do gateway](../api/apps/translation-gateway/src/test/java/com/toonlira/translationgateway/infrastructure/persistence/GatewaySchemaMigrationTest.java)

## Web

Consulte os READMEs da [aplicação principal](../web/apps/toonlira/README.md)
e da [landing](../web/apps/landing-page/README.md) para builds, variáveis e
proxies de desenvolvimento. O [Firebase Hosting](../firebase.json) configura
targets separados e usa fallback para `index.html` nas rotas da aplicação
principal. Para outro servidor de arquivos estáticos, preserve esse
fallback e encaminhe `/api` quando o build usar API no mesmo domínio.

Em implantação atrás de proxy, defina TLS, a lista de origens permitidas, os
headers de encaminhamento, o cookie seguro e os limites de requisições.
Restrinja OpenAPI e os endpoints operacionais conforme o ambiente.

## Operação e entrega

- Verifique a saúde do Core e a conectividade com PostgreSQL, MongoDB,
  Neo4j, Redis e RabbitMQ. Configure alertas de latência, 5xx, saturação do
  pool de conexões, disco e memória com limites baseados na carga medida.
- Mantenha backups, procedimento de restauração, estratégia de rollback da
  aplicação e acompanhamento de mudanças de schema. Verifique que os logs
  omitem credenciais, tokens e dados que o serviço trata como privados.
- O pipeline de entrega permanece no
  [registro de dívida técnica](tech-debt.md#dt-03-pipeline-de-entrega--adiado-não-prod).
  Os workflows de documentação e verificação do monorepo executam checks em PRs.
