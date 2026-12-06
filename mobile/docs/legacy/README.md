# Histórico mobile

Este diretório preserva artefatos sem autoridade normativa atual. Um item aqui
não define comportamento, gate ou roadmap; a fonte vigente deve ser localizada
pelo [`registry SDD`](../specs/registry.md).

Nenhum documento deste diretório deve ser apagado sem aprovação humana
individual.

## Planejamento inicial do produto

- [Plano de implementação inicial](https://github.com/Ruan-Moraes/Manga-Reader/blob/a4d89af59bbadf7889e77e4fb8b49664b20c6c1b/mobile/docs/plans/product-implementation.md)
- [Mapa original de cobertura dos requisitos](https://github.com/Ruan-Moraes/Manga-Reader/blob/a4d89af59bbadf7889e77e4fb8b49664b20c6c1b/mobile/docs/references/requirements-coverage-map.md)
- [Gaps e conflitos na reconciliação de agosto](https://github.com/Ruan-Moraes/Manga-Reader/blob/a4d89af59bbadf7889e77e4fb8b49664b20c6c1b/mobile/docs/references/product-gaps-and-conflicts.md)

## Design e revisão visual

- [Prompt original de implementação do kit mobile](PROMPT-implementar-design-kit.md)
- [Prompt da segunda fase do kit](PROMPT-design-kit-fase-2.md)
- [Registro da revisão tela a tela de novembro](2026-11-13-revisao-tela-a-tela-handoff.md)

## Histórico das revalidações globais

Os registros individuais de review e drift indicam quais marcos abaixo se aplicam a cada feature. Essas revalidações da árvore preservam os resultados e os verdicts originais. A evidência física permanece nos registros da própria feature.

### Revalidação de 2026-08-30

Revalidação global de 2026-08-30: checksum da working tree atualizado após a
manutenção dos TODOs de auth/review local. A referência é global por definição
do validador; não representa nova inspeção nativa desta feature.

### Auditoria de performance de 2026-09-05

Rebase documental de performance (2026-09-05): checksum global atualizado pela inclusão da auditoria e da MOB-DEC-007; runtime preservado por comparação SHA-256. Não representa nova verificação física nem alteração de verdict.

### Correções C01, C03 e C04

Rebase C01/C03/C04 (2026-09-06): checksum global atualizado após correções de numeração do leitor, persistência da validação e limite de resposta. Escopo e validações em review de performance (arquivo externo: `perfomance_app/mobile/docs/active/performance-evidence/corrections-2026-09-06/review.md`). Não representa nova verificação física das demais features.

### Correções C02 e C05

Rebase C02/C05 (2026-09-06): checksum global atualizado após virtualização do leitor e download de exportação para arquivo. Escopo e validação (arquivo externo: `perfomance_app/mobile/docs/active/performance-evidence/corrections-c02-c05-2026-09-06/review.md`). Não representa nova verificação física das demais features.

### Consolidação de 2026-09-06

Consolidação documental (2026-09-06): checksum global atualizado após reconciliar o estado de performance; runtime e verdict preservados. Registro (arquivo externo: `perfomance_app/mobile/docs/active/performance-evidence/consolidation-2026-09-06/review.md`). Sem nova validação física.

### Preparação do commit de 2026-09-06

Preparação de commit (2026-09-06): rebase global após excluir scripts avulsos de ensaio, listagens Git e metadados do sistema dos arquivos versionados, conforme solicitação humana. Resultados históricos preservados; runtime e verdict inalterados.

### Correção C06

Rebase C06 (2026-09-12): referência global recalculada para a árvore local com recuperação compartilhada. Escopo (arquivo externo: `perfomance_app/mobile/docs/active/performance-evidence/recovery-2026-09-12/review.md`). Não altera verdict nem valida implementações locais de outras tarefas ou medições físicas.
