# Arquitetura e ciclo de vida

Use o [contrato de processamento volátil](../../../../../docs/volatile-processing-architecture.md)
para as regras da v2 e o [README do serviço](../../README.md) para rotas e
execução. O [índice do gateway](../README.md) reúne as demais áreas.

## Processamento volátil

- [Plano arquitetural](translation-gateway-plan.md) — visão do gateway e relação com as specs mobile.
- [Porte da pipeline](volatile-pipeline-port.md) — o que foi portado e verificações ainda abertas.
- [Camada de linguagem](language-layer.md) — configuração, limites atuais e evidência histórica.

## Investigações e planejamento

- [Renderização híbrida](hybrid-rendering-options-2026-10-18.md) — proposta exploratória acompanhada em DT-76.
- [Cotas e assinaturas](quotas-and-plans.md) — fotografia de novembro e acesso à proposta comercial vigente.

## Histórico da pipeline com armazenamento

Estes registros preservam decisões e testes do ciclo anterior. A v2 entrega
resultado na mesma resposta e guarda somente recibos operacionais. Para os
artefatos de encerramento da infraestrutura anterior, veja o [histórico do gateway](../legacy/README.md).

- [cleanup-isolation.md](cleanup-isolation.md) — Isolamento do purge por objeto — plano antes do código
- [cleanup-owned-objects-2026-10-12.md](cleanup-owned-objects-2026-10-12.md) — Cleanup de referências de um job — 2026-10-12
- [chapter-memory.md](chapter-memory.md) — Memória do capítulo persistida e validação antiga do glossário
- [lifecycle-retention.md](lifecycle-retention.md) — Retenção terminal e original — plano de implementação
- [location-disclosure-draft.md](location-disclosure-draft.md) — Rascunho de localização para revisão — 2026-10-02
- [original-retention.md](original-retention.md) — Retenção original por snapshot — plano anterior ao código
- [private-result-downloads.md](private-result-downloads.md) — Disponibilização privada — plano incremental da TASK-006
- [result-acknowledgement.md](result-acknowledgement.md) — ACK e limpeza remota do resultado
- [result-expiration.md](result-expiration.md) — Expiração consultável — plano anterior ao código
- [result-query-delivery.md](result-query-delivery.md) — Entrega privada nas consultas — plano anterior ao código
- [result-retention-snapshot.md](result-retention-snapshot.md) — Retenção de resultado imutável — plano antes do código
- [translation-contracts.md](translation-contracts.md) — Contratos internos de tradução — TASK-001 (fotografia)
- [translation-progress-2026-10-17.md](translation-progress-2026-10-17.md) — Tradução de obras — mapa de progresso em 2026-10-17
- [translation-stage-schema-plan.md](translation-stage-schema-plan.md) — Plano de dados — etapa de tradução (MOB-FEAT-019)
