# Drift audit — MOB-FEAT-014

Data: 2026-08-15

- Implementação auditada: working-tree sha256:751f485409b07f18d689b9d6ab37b2b133be8503c09c2e2ca570a8c5ac7bf1d3
- Status da feature: `implemented`

## Divergências

Nenhuma divergência normativa. O runtime, schema v6, i18n, cobertura, tasks,
review e registry refletem os sete idiomas e 42 pares aprovados.

## Contadores

- `mismatch`: 0
- `undocumented`: 0
- arquivos runtime descobertos: 0
- caminhos obsoletos: 0
- violações de gate: 0
- verificações abertas: 0

## Escopo auditado

Spec, tasks, registry, coverage, dependência e gate; domínio e repositories de
draft/projeto; migration SQLite v6; controller/hook/UI; i18n pt-BR/en-US/es-ES;
testes de 42 pares, upgrade, FK e rollback; boundaries FSD.

Não houve ampliação para detecção automática, OCR, processamento remoto,
provider, tradução, renderização, biblioteca final, conta ou Core.

Registros históricos de revalidação global aplicáveis a esta revisão: [Revalidação de 2026-08-30](../../../legacy/README.md#revalidação-de-2026-08-30), [Auditoria de performance de 2026-09-05](../../../legacy/README.md#auditoria-de-performance-de-2026-09-05), [Correções C01, C03 e C04](../../../legacy/README.md#correções-c01-c03-e-c04), [Correções C02 e C05](../../../legacy/README.md#correções-c02-e-c05), [Consolidação de 2026-09-06](../../../legacy/README.md#consolidação-de-2026-09-06), [Preparação do commit de 2026-09-06](../../../legacy/README.md#preparação-do-commit-de-2026-09-06), [Correção C06](../../../legacy/README.md#correção-c06).
