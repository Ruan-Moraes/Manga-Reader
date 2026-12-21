# Orçamento mensal de processamento no Google Cloud

O gateway admite até **R$ 100 de reservas estimadas por mês**, compartilhadas
por todas as instalações e réplicas que usam o mesmo PostgreSQL. A V16 cria
uma linha por mês de São Paulo e moeda BRL na primeira reserva. Cada implantação
com banco separado tem seu próprio limite. Atualize todas as réplicas antes de
liberar tráfego. Instâncias antigas e chamadas anteriores à migração não entram
no contador. Se já houve gasto no mês, desconte-o do saldo inicial antes de liberar
o serviço ou aguarde o mês seguinte.

## Como funciona

1. Cada cliente reserva centavos inteiros antes de enviar o pedido. O banco
   confirma a transação independente antes da chamada. A atualização condicional
   protege contra concorrência e sobrevive ao rollback da página.
2. Sem saldo suficiente, a chamada é bloqueada. Para etapas obrigatórias a
   resposta é HTTP 429 com `quota-exceeded` e `retryable=false`. O recibo de
   uma tentativa iniciada preserva esse código. Uma etapa opcional pode ser
   omitida. Uma etapa anterior já enviada continua contabilizada.
3. Erro de banco impede o envio que dependia da reserva. Timeout, queda do
   processo ou retorno sem o envelope esperado conservam o valor reservado.
   Os clientes estão configurados para uma única tentativa.
4. A tradução ajusta o valor uma vez ao receber o texto do modelo esperado,
   no mês da reserva. Se a saída custar mais que o saldo disponível, a diferença
   fica em `excess_cents` e consome as próximas liberações antes de reabrir saldo.
   O mês seguinte começa sem dívida acumulada. A purga dos recibos não zera a cota.

As cotas diárias, a janela de teste e a idempotência continuam independentes.
As capabilities exibem limites de tentativas. A consulta financeira fica restrita
ao operador. O log `gcp-budget` mostra as reservas e os ajustes em centavos,
sem conteúdo da página. Para consultar o mês atual, inclusive antes da primeira reserva, use

```sql
WITH period AS (
    SELECT date_trunc('month', CURRENT_TIMESTAMP AT TIME ZONE 'America/Sao_Paulo')::date AS month_start
)
SELECT month_start, COALESCE(reserved_cents, 0) / 100.0 AS reservado_brl,
       COALESCE(excess_cents, 0) / 100.0 AS excedente_brl,
       (10000 - COALESCE(reserved_cents, 0)) / 100.0 AS disponivel_brl
FROM period LEFT JOIN gcp_monthly_budget USING (month_start);
```

## Estimativa de planejamento

`GcpRates` usa R$ 7 por dólar como hipótese com margem e arredonda cada RPC
para cima. Não considera franquias, créditos ou descontos. Revisar preços,
câmbio e impostos antes de ativar e sempre que mudar o modelo ou a região.
Referências consultadas em 20/12/2026.

| Chamada | Valor adotado |
| --- | --- |
| [Vision Document Text Detection](https://cloud.google.com/vision/pricing) | US$ 1,50 por mil imagens. Reserva R$ 0,02 por imagem, inclusive mosaicos. |
| [Translation LLM](https://cloud.google.com/products/translate/pricing) | US$ 10 por milhão de caracteres de entrada e por milhão de saída. Conta pontos de código do HTML enviado. Reserva para saída o maior entre 30 mil e quatro vezes a entrada. |
| [Gemini 3.8 Flash no Vertex AI](https://cloud.google.com/model-garden/pricing) | US$ 2 e US$ 9 por milhão de tokens de entrada e saída respectivamente, com margem. Estima um token por byte UTF-8 de instrução e mensagem, mais 4.096 para estrutura e 16.384 de saída. Outros modelos ficam bloqueados. |

Exemplo com 1.000 caracteres de entrada e 1.200 de saída no Translation LLM.
A reserva inicial é R$ 2,17 e o ajuste libera R$ 2,01. Com uma chamada Vision,
o total estimado fica em R$ 0,18. Perto do teto, uma página pode ser recusada
mesmo que seu custo final fosse inferior ao saldo.

**Limite da garantia.** A cota restringe reservas, sem impor um teto à fatura
do Google. A saída real pode superar a previsão. Preços, conversão, tributos,
datas de contabilização e tokens podem divergir. Cloud Run, armazenamento,
rede, outros projetos, ferramentas de avaliação externas ao serviço e chamadas
feitas fora desses clientes ficam fora do controle. Confira também o Cloud
Billing. A migração não altera faturamento, alertas ou cotas do Google.
