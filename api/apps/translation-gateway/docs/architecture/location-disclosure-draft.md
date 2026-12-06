# Rascunho de localização para revisão — 2026-10-02

> Registro histórico do ciclo anterior ao processamento volátil. Preserva a proposta textual de localização para a infraestrutura com armazenamento.
> O [contrato vigente](../../../../../docs/volatile-processing-architecture.md) descreve a v2.

> Não aprovado, não publicado e não vinculante. Não substituir Termos ou
> Privacidade públicos por este texto sem revisão jurídica e aprovação de Ruan.

O disclosure operacional `2026-09-07.v1` descreve uma geografia anterior e está
revogado para novos uploads. A futura versão deve distinguir onde ficam o
gateway/armazenamento temporário, onde roda o OCR e o alcance do endpoint de
tradução. Textos propostos para conferência editorial nos três idiomas:

| Idioma | Texto proposto                                                                                                                                                                                                                                                                                                           |
| ------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| pt-BR  | O gateway e os dados temporários ficam na região `southamerica-east1` (Brasil). O OCR usa o endpoint regional `us` do Cloud Vision. A tradução usa o endpoint global do Cloud Translation Advanced; não há garantia de que o processamento da tradução ocorra nos EUA ou em outra região específica.                     |
| en-US  | The gateway and temporary data stay in the `southamerica-east1` (Brazil) region. OCR uses the Cloud Vision `us` regional endpoint. Translation uses the Cloud Translation Advanced global endpoint; translation processing is not guaranteed to occur in the US or any other specific region.                            |
| es-ES  | El gateway y los datos temporales permanecen en la región `southamerica-east1` (Brasil). El OCR usa el endpoint regional `us` de Cloud Vision. La traducción usa el endpoint global de Cloud Translation Advanced; no se garantiza que el procesamiento de la traducción ocurra en EE. UU. ni en otra región específica. |

Antes do primeiro upload, conferir o texto completo das políticas publicadas,
retenção, transferência internacional, política de treinamento, URLs HTTPS e
uma **nova** versão de disclosure aprovada pelo operador. Esta etapa não muda
as páginas legais nem habilita o gateway.
