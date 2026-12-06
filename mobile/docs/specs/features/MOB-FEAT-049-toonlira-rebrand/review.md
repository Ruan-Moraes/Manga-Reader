# Review — MOB-FEAT-049

- Spec revisada: `spec.md`
- Implementação/revisão: commit 1b07b7c708390f52ad8ddd8920fc820f4e009883 ([revalidação automatizada da integração](../../../active/mobile-automation-2026-12-06.md)).
- Referência histórica da revisão original: working-tree sha256:751f485409b07f18d689b9d6ab37b2b133be8503c09c2e2ca570a8c5ac7bf1d3
- Gate na entrada do planejamento: `open`
- Dependências verificadas: nenhuma
- Verdict: `verification-pending`

Os resultados abaixo registram a execução original. Os scripts de marca foram
movidos depois para [`scripts/brand/`](../../../../../scripts/brand/).

## Findings

O rebrand funcional está íntegro e já foi validado nas plataformas informadas
pelo usuário. O gate global de formatação está vermelho no baseline e nos novos
arquivos, e não pode ser corrigido com rewrite automático conforme AGENTS.md.

## Critérios e evidências

| Critério | Implementado | Evidência verificada                             | Resultado            |
| -------- | ------------ | ------------------------------------------------ | -------------------- |
| AC-001   | sim          | `app.json` e geração central                     | pass                 |
| AC-002   | sim          | `brand.test.mjs`, generate/check e rebrand/check | pass                 |
| AC-003   | sim          | nomes privados Toonlira sem migração cross-brand | pass                 |
| AC-004   | sim          | locales e gates funcionais                       | verification-pending |

## Gates

| Comando                                          | Resultado                     |
| ------------------------------------------------ | ----------------------------- |
| `node --test scripts/brand/tests/brand.test.mjs` | pass — 11 testes              |
| `node scripts/brand/brand.mjs generate --check`  | pass                          |
| `node scripts/brand/brand.mjs rebrand --check`   | pass — 0 acionáveis           |
| `pnpm typecheck`, `lint`, `lint:fsd`             | pass                          |
| `pnpm format:check`                              | fail — baseline exige revisão |

## Mudanças fora da spec

- Nenhuma.

## Conclusão

Comportamento aprovado; TASK-004 mantém o status em verificação até o gate de
formatação ser saneado com revisão manual.

## Integração MOB-FEAT-052

Checksum global atualizado após o refinamento aprovado de gestos do leitor.
A evidência histórica acima não é renovada por este vínculo; suas pendências
continuam abertas. Ver [review do refinamento](../MOB-FEAT-052-reader-gestures/review.md).

Registros históricos de revalidação global aplicáveis a esta revisão: [Correção C06](../../../legacy/README.md#correção-c06).
