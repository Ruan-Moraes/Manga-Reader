# Drift audit — MOB-FEAT-028

## Adendo de largura das etapas — 2026-08-30

O pedido explícito de ocupar toda a largura útil está registrado na spec e
implementado em `ProgressSteps`, preservando padding, estados, semântica e i18n.
A revisão e os resultados automatizados constam em `review.md`. A prévia web
falhou antes de exibir a tela; a confirmação visual permanece pendente, assim
como as pendências globais anteriores. Nenhum checksum global foi renovado.

SHA-256 do componente revisado: `9992603792232b9b674fa9fd47061a68101bec7456d8db8ded7005334760490c`.

## Adendo da correção — 2026-08-30

Status atual: `verification-pending`. A implementação de Continuar corresponde
à navegação e à preservação de estado de AC-003/004; estados e localização
estão cobertos pelos testes de AC-005/013. Nenhuma mudança de persistência,
etapa de domínio ou requisito foi introduzida. O mapa individual foi atualizado
para o painel, a página e o novo teste.

Verificações abertas da correção: 3 (TASK-010/015/016). TypeScript, lint, FSD,
formato e 481 testes passaram. `pnpm check` encontra somente divergências de
checksum de reviews, também presentes antes da mudança. Não foram renovadas
reviews de outras features para forçar o gate. A auditoria nativa confirmou
continuidade e ordem com cinco páginas; fonte ampliada permanece pendente.

Detalhes reproduzíveis: `evidence/continue-existing-import.md`.
O registro abaixo é histórico e não declara zero pendências da correção atual.

## Auditoria histórica

Data: 2026-08-22

- Implementação auditada: working-tree sha256:751f485409b07f18d689b9d6ab37b2b133be8503c09c2e2ca570a8c5ac7bf1d3
- Status da feature: `implemented`

## Divergências

Nenhuma divergência normativa. A implementação recebeu uma segunda passagem
visual cujos critérios estão consolidados nas specs e evidências. TASK-010 e
TASK-016 foram fechadas com auditoria física em simulador, incluindo tamanho
dinâmico ampliado, temas, teclado e rotação.

## Contadores

- `mismatch`: 0
- `undocumented`: 0
- arquivos runtime descobertos: 0
- caminhos obsoletos: 0
- violações de gate: 0
- verificações abertas: 0

## Escopo auditado

Spec, tasks, registry, coverage, tema, primitivas compartilhadas, launcher,
autenticação, settings, jornada offline, reader, i18n, testes e boundaries FSD.
Não houve ampliação para capacidades futuras.

Registros históricos de revalidação global aplicáveis a esta revisão: [Revalidação de 2026-08-30](../../../legacy/README.md#revalidação-de-2026-08-30).

## Referência verificável da correção — 2026-08-30

SHA-256 por arquivo do escopo revisado (executar `shasum -a 256 <caminho>`
em `mobile/`). Inclui as alterações anteriores presentes nesses arquivos;
não certifica mudanças fora desta correção nem substitui a referência global
histórica exigida pelo gate de specs.

```text
6025c3693046130dbb685927bfcdc9532bc86e694333c10ecdefafe6ecf07177  src/features/import-local-media/ui/ImportLocalMediaPanel.tsx
164b9214d88b9b7ad0d99e58427b41b8e3bffc1911306d9fc77cefaac40be6af  src/features/import-local-media/ui/__tests__/ImportLocalMediaPanel.test.tsx
afbc5385e65426d55ec344e6a9808d8c211ea361ff6d7d302df95aaf9efab6f2  src/pages/offline-translation/ui/OfflineTranslationPage.tsx
adac6b52b3f594e3b083502398f37e75409f8260e2d421d4016449a493501c38  src/pages/offline-translation/ui/__tests__/OfflineTranslationPage.test.tsx
2c2470f105063563d72ea92add72fc4a0d3698f0a5c579b5b17bf90f2aaa5e18  src/shared/i18n/locales/pt-BR/launcher.json
2df77d16b483f7d372d7bb99a7d11b58771efa27a4d73656b0f99b4b41c81435  src/shared/i18n/locales/en-US/launcher.json
da14c821f7ad89945e5b37760db6cc63427912a165980e6c4f3855b710b5cb90  src/shared/i18n/locales/es-ES/launcher.json
```

Registros históricos de revalidação global aplicáveis a esta revisão: [Auditoria de performance de 2026-09-05](../../../legacy/README.md#auditoria-de-performance-de-2026-09-05), [Correções C01, C03 e C04](../../../legacy/README.md#correções-c01-c03-e-c04), [Correções C02 e C05](../../../legacy/README.md#correções-c02-e-c05), [Consolidação de 2026-09-06](../../../legacy/README.md#consolidação-de-2026-09-06), [Preparação do commit de 2026-09-06](../../../legacy/README.md#preparação-do-commit-de-2026-09-06), [Correção C06](../../../legacy/README.md#correção-c06).
