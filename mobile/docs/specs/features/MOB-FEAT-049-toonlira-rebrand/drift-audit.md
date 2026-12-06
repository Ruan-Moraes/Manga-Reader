# Drift audit — MOB-FEAT-049

- Data: 2026-09-08
- Implementação auditada: working-tree sha256:751f485409b07f18d689b9d6ab37b2b133be8503c09c2e2ca570a8c5ac7bf1d3
- Status da feature: `verification-pending`

## Escopo auditado

- Fonte central, artefato mobile, manifesto, persistência, locales, testes de
  geração, auditoria de ocorrências e coverage.

## Divergências

| Severidade | Evidência      | Classificação        | Ação           |
| ---------- | -------------- | -------------------- | -------------- |
| baixa      | `format:check` | dívida de formatação | revisão manual |

## Contadores derivados

- `mismatch`: 0 funcional; 1 de formatação.
- `undocumented`: 0
- arquivos runtime descobertos: 0
- caminhos obsoletos: 0
- violações de gate funcional: 0

## Pendências de verificação

- TASK-004 — sanear `format:check` sem rewrite automático de JSX.

Registros históricos de revalidação global aplicáveis a esta revisão: [Correção C06](../../../legacy/README.md#correção-c06).
