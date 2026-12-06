---
name: sdd-reviewer
description: Revisa implementação, testes e tasks do Toonlira Mobile contra uma Target Spec aprovada. Use após execução, antes de considerar uma feature concluída, ou quando for necessário emitir review rastreável com findings e verdict.
---

# SDD Reviewer

## Fluxo

1. Ler spec aprovada, tasks, decisões, baselines afetados, `coverage.json` e `_templates/review.md`.
2. Confirmar que o gate estava aberto antes do planejamento e que todas as dependências declaradas estavam `implemented` ou `verification-pending`.
3. Comparar cada `AC-*` com comportamento implementado e evidência, sem confiar apenas nos checkboxes.
4. Procurar requisitos ausentes, comportamento extra, regressões, violações FSD/i18n/tema e testes frágeis.
5. Confirmar que cada arquivo implementado está mapeado ao `AC-*` ou baseline correspondente e rodar `pnpm check`.
6. Criar ou atualizar `review.md` com findings priorizados e verdict `approved`, `changes-requested` ou `verification-pending`. Use `verification-pending` quando o código tiver sido executado e restar uma verificação real prevista no contrato.

## Regras

- Não modificar a Target Spec para fazer a implementação passar.
- Não aprovar critério sem evidência adequada.
- Distinguir código divergente de spec divergente; mudança de intenção volta ao Spec Architect e à aprovação humana.
- Implementação iniciada com gate bloqueado exige `changes-requested`, mesmo que os ACs pareçam atendidos.

## Saída

Entregar findings com arquivo/local, matriz `AC-* → implementação → evidência`, cobertura de arquivos, gates, mudanças fora de escopo e verdict explícito. Arquivo runtime descoberto ou requisito sem evidência exige `changes-requested`.
