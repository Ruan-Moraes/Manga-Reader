# Drift audit — MOB-FEAT-044

Data: 2026-08-31.

- Implementação auditada: working-tree sha256:751f485409b07f18d689b9d6ab37b2b133be8503c09c2e2ca570a8c5ac7bf1d3
- Status: `verification-pending`

## Resultado

Spec corresponde ao plano explicitamente aprovado pelo usuário. Dois campos
substituem os ChoiceGroup; a folha e as regras de idioma são reutilizadas.
Labels, nota e recomendação existem nos três locales. Nenhuma migration,
dependência, API, controller ou navegação foi alterada.

Coverage preserva os contratos anteriores e adiciona referências individuais
aos critérios 044 nos componentes, testes e locales. Capturas e relatórios têm
classificação evidence. Cada AC possui uma linha própria em tasks e review.
TASK-004 e TASK-005 ficam abertas para verificações nativas/gate global.

Não foram alterados os checksums de outras features. O checksum desta feature
representa o snapshot completo compartilhado; não implica aprovação de mudanças
concorrentes nem substitui evidência nativa ausente.

## Contadores locais

- Arquivos runtime novos sem mapa: 0 (nenhum arquivo runtime criado).
- Critérios sem evidência classificada: 0.
- Divergências de intenção detectadas no escopo 044: 0.
- Verificações abertas: 2 tasks.
- Pendência global preexistente: checksums de 20 reviews históricas.

Registros históricos de revalidação global aplicáveis a esta revisão: [Auditoria de performance de 2026-09-05](../../../legacy/README.md#auditoria-de-performance-de-2026-09-05), [Correções C01, C03 e C04](../../../legacy/README.md#correções-c01-c03-e-c04), [Correções C02 e C05](../../../legacy/README.md#correções-c02-e-c05), [Consolidação de 2026-09-06](../../../legacy/README.md#consolidação-de-2026-09-06), [Preparação do commit de 2026-09-06](../../../legacy/README.md#preparação-do-commit-de-2026-09-06), [Correção C06](../../../legacy/README.md#correção-c06).
