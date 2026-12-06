# Documentação do Translation Gateway

O [README do serviço](../README.md) reúne comandos, configuração e o contrato
em uso. Consulte também os [princípios de correção](principios-de-correcao.md)
e o [índice de scripts](../scripts/README.md).

| Área | Conteúdo |
| --- | --- |
| [Arquitetura](architecture/README.md) | Contratos de tradução, entrega, retenção, glossário e ciclo de vida. |
| [Renderização](rendering/README.md) | Contratos, codec, fontes, composição e auditorias de qualidade visual. |
| [Avaliação de OCR](ocr-evaluation/README.md) | Protocolo, catálogo, calibração e experimentos de layout. |
| [Runtime nativo](native-runtime/README.md) | Java, empacotamento, fontes e base das imagens. |
| [Segurança](security/README.md) | Revisões e evidências sobre a segurança do gateway. |
| [Verificação](verification/README.md) | Testes v2, evidências Linux e Android, e operação em ambiente privado. |
| [Isolamento do worker](worker-isolation/README.md) | Registros históricos de isolamento em Cloud Run e VM. |
| [Histórico](legacy/README.md) | Ciclo anterior ao processamento volátil e atalhos de v1. |

O [POM](../pom.xml) declara Java 25. O [Dockerfile do ciclo anterior](../Dockerfile)
ainda usa Java 23. Para a v2, siga a [execução vigente](../README.md#configuração-e-execução).
Os registros datados descrevem a configuração da sua execução. Consulte a
[política de documentação do Toonlira](../../../../docs/documentation-policy.md).
