# Renderização

Contratos do renderer, codec, fontes, composição e provas operacionais. O
[porte para a v2](../architecture/volatile-pipeline-port.md) descreve a
renderização em memória. O [índice do gateway](../README.md) reúne as demais áreas.

## Composição e regressão

- [Inpainting](inpainting.md) — tratamento de falas sobre arte e a comunicação da v2 com a filha nativa.
- [Regressão visual](visual-regression.md) — testes por região e portão do corpus.

## Planos e evidências de implementação

Os planos e medidas abaixo descrevem a versão indicada em cada documento.
Vários cobrem a pipeline anterior com armazenamento e worker separado.

- [rendering-archive.md](rendering-archive.md) — Admissão do renderer no JAR Boot — 2026-10-04
- [rendering-call-deadline.md](rendering-call-deadline.md) — Prazo e posse da chamada de render — plano, 2026-10-04
- [rendering-cloud-validation.md](rendering-cloud-validation.md) — Validação operacional da 020 no Google Cloud
- [rendering-codec.md](rendering-codec.md) — Codec da renderização — plano e preparação local
- [rendering-contracts.md](rendering-contracts.md) — Renderer — contratos e plano do primeiro incremento
- [rendering-files.md](rendering-files.md) — Renderer de arquivos — plano de execução, 2026-10-03
- [rendering-fonts.md](rendering-fonts.md) — Fontes da renderização — plano e recursos verificados
- [visual-quality-roadmap-2026-11-14.md](visual-quality-roadmap-2026-11-14.md) — Qualidade visual da tradução: estado e pendências (auditoria Ubunchu!)
- [rendering-glibc-integration.md](rendering-glibc-integration.md) — Integração local glibc do renderer — 2026-10-10
- [rendering-glibc-preparation.md](rendering-glibc-preparation.md) — Preparação local Java 23/glibc — 2026-10-10
- [rendering-isolation.md](rendering-isolation.md) — Isolamento do renderer — plano incremental, 2026-10-04
- [rendering-linux-resources.md](rendering-linux-resources.md) — Recursos e fault injection Linux — plano, 2026-10-04
- [rendering-linux.md](rendering-linux.md) — Renderer Linux local — 2026-10-04
- [rendering-memory-admission.md](rendering-memory-admission.md) — Pré-requisito de memória do modo nativo — 2026-10-07
- [rendering-memory-policy.md](rendering-memory-policy.md) — libwebp com orçamento total — plano incremental, 2026-10-05
- [rendering-native-build.md](rendering-native-build.md) — Preparação local libwebp — plano, 2026-10-04
- [rendering-native-codec.md](rendering-native-codec.md) — Codec libwebp FFM — plano de integração local, 2026-10-04
- [rendering-native-distribution.md](rendering-native-distribution.md) — Distribuição local fixada do codec — 2026-10-05
- [rendering-native-image.md](rendering-native-image.md) — Imagem nativa opt-in — 2026-10-10
- [rendering-native-limits.md](rendering-native-limits.md) — Limites da filha nativa — 2026-10-05
- [rendering-native-raster.md](rendering-native-raster.md) — Raster nativo compartilhado — plano, 2026-10-04
- [rendering-paint.md](rendering-paint.md) — Caixa limpa — plano geométrico
- [rendering-parent-address.md](rendering-parent-address.md) — Endereço virtual do pai — experimento local, 2026-10-07
- [rendering-persistence.md](rendering-persistence.md) — Persistência do renderer — plano anterior ao código
- [rendering-security-refresh-2026-10-12.md](rendering-security-refresh-2026-10-12.md) — Scan offline do pacote corrigido — 2026-10-12
- [rendering-supervised-native.md](rendering-supervised-native.md) — FFM supervisionado — parcela local, 2026-10-05
- [rendering-text.md](rendering-text.md) — Composição textual — plano do adapter raster
- [rendering-visual-review-2026-10-12.md](rendering-visual-review-2026-10-12.md) — Galeria sintética para revisão visual — 2026-10-12
- [rendering-worker-linux.md](rendering-worker-linux.md) — Plano da prova do worker Spring em Linux
- [rendering-worker-oom.md](rendering-worker-oom.md) — OOM no worker — protocolo local, 2026-10-07
- [rendering-worker.md](rendering-worker.md) — Worker do renderer — plano anterior ao código
- [worker-sdk-resources.md](worker-sdk-resources.md) — SDKs no worker Linux — protocolo local, 2026-10-09

## Auditoria de qualidade visual

- [Roteiro da auditoria · 15/11/2026](auditoria-2026-11-15.md)
- [Resultado da segunda rodada](auditoria-rodada-2-2026-11-15.md)
- [Fidelidade ao original japonês do capítulo 1](fidelidade-cap1-2026-11-15.md)

## Outros arquivos

- [rendering-cloud-validation-record.example.json](rendering-cloud-validation-record.example.json)
