# Drift audit — MOB-FEAT-022

> Registro histórico do transporte v1. A execução com URLs assinadas e as demais referências ao v1 descrevem a revisão original. A verificação física do [contrato v2](spec.md#integração-com-a-pipeline-volátil--2026-11-21) segue em aberto.

- Data: 2026-11-18
- Implementação auditada: commit cbe01c36da794b52c154aca887e128517a26d457
- Status da feature: `verification-pending`

## Escopo auditado

Foram conferidos:

- spec, tasks, review e código;
- testes e `coverage.json`;
- o gate aberto depois de a 021 ir para `verification-pending`;
- a supersessão parcial da regra "primeira página" da 017.

## Divergências

| Severidade | Evidência                                                  | Classificação                | Ação    |
| ---------- | ---------------------------------------------------------- | ---------------------------- | ------- |
| —          | 017 "só a primeira página" substituída (testes reescritos) | declarado no contexto da 022 | nenhuma |

## Contadores derivados

- `mismatch`: 0
- `undocumented`: 0
- arquivos runtime descobertos: 0
- caminhos obsoletos: 0
- violações de gate: 0

## Pendências de verificação

- TASK-006: verificação física Android e um capítulo real contra o gateway.
