# Drift audit — MOB-FEAT-023

> Registro histórico do transporte v1. A execução com URLs assinadas e as demais referências ao v1 descrevem a revisão original. A verificação física do [contrato v2](spec.md#integração-com-a-pipeline-volátil--2026-11-21) segue em aberto.

- Data: 2026-11-20
- Implementação auditada: commit 5a93c040f36dc0c942e09d8bdb4af0de18fc2375
- Status da feature: `verification-pending`

## Escopo auditado

Foram conferidos:

- spec, tasks, review e código;
- testes e `coverage.json`;
- a dependência da 022;
- o contrato do gateway: manifesto `1.2` e `PageSubmission.glossary`.

## Divergências

| Severidade | Evidência | Classificação             | Ação    |
| ---------- | --------- | ------------------------- | ------- |
| —          | —         | sem divergência conhecida | nenhuma |

## Contadores derivados

- `mismatch`: 0
- `undocumented`: 0
- arquivos runtime descobertos: 0
- caminhos obsoletos: 0
- violações de gate: 0

## Pendências de verificação

- TASK-006: verificação física Android e ponta a ponta com URLs assinadas reais.
