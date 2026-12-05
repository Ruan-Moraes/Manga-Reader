# Documentação mobile

Esta é a raiz documental canônica do aplicativo mobile. A classificação abaixo
define autoridade e ciclo de vida; documentos informativos não substituem uma
Target Spec aprovada.

| Diretório                     | Autoridade  | Conteúdo                                                |
| ----------------------------- | ----------- | ------------------------------------------------------- |
| [`specs/`](specs/README.md)   | normativa   | baselines, Target Specs, templates, registry e coverage |
| [`decisions/`](decisions/)    | normativa   | decisões arquiteturais `MOB-DEC-*`                      |
| [`active/`](active/)          | operacional | relatórios correntes que sustentam os gates             |
| [`plans/`](plans/)            | informativa | planos de execução e migrações                          |
| [`references/`](references/)  | informativa | mapas, riscos e análises de apoio                       |
| [`legacy/`](legacy/README.md) | histórica   | material preservado sem autoridade atual                |
| [`ui-captures/`](ui-captures/README.md) | evidência | capturas de interface e roteiro de reprodução |

Pontos de entrada operacionais permanecem na raiz do módulo:
[`README.md`](../README.md) para execução e [`AGENTS.md`](../AGENTS.md) para os
guardrails SDD.

## Fluxo recomendado

1. Consulte o [`registry`](specs/registry.md) e o
   [`coverage.json`](specs/coverage.json).
2. Trate `specs/` e `decisions/` como fontes normativas.
3. Use planos e referências apenas como contexto; qualquer mudança de intenção
   exige uma Target Spec aprovada.
4. Mova material obsoleto para `legacy/`; exclusão documental exige aprovação
   humana individual.

[Auditoria e correções de design mobile](plans/auditoria-design-mobile.md) reúne o roteiro de revisão visual, padronização e validação de FPS.

[Revisão tela a tela](plans/2026-11-13-revisao-tela-a-tela.md) acompanha a passagem por cada tela do app resolvendo problemas de design e de performance.

## Tradução

- [Referência de tradução e capítulos](references/translation-and-chapters-flow.md).
- [Verificação do gateway](../../api/apps/translation-gateway/docs/verification/README.md).
- [Histórico de validações entre mobile e gateway](../../docs/history/README.md).

## Arquivo de performance

Materiais e ferramentas de performance foram movidos para `perfomance_app/`,
pasta irmã deste repositório, por solicitação do proprietário.
