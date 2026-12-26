# Toonlira · Retomada do gateway de tradução

Atualizado em 26/12/2026. Trabalhe em `codex/organizar-toonlira`. A integração
`6f88f28c` já contém o OCR até `173c50da`, a main até `b611d196` e as
correções de Core e Web até `f358c67e`. As instruções antigas para recuperar
sete ou três fontes pequenas estão superadas.

## Próxima tarefa

**Separar, na cópia de análise, os traços de balão conectados às letras
manuscritas japonesas.** Comece pelos componentes que ainda tocam a borda
inferior após o isolamento horizontal. Preserve os sinais diacríticos,
os traços longos das letras e a arte original. Se não houver evidência
suficiente para separar os traços, conserve a imagem e sinalize a dúvida.

1. Confira `git status`, leia `AGENTS.md` e os [princípios de correção](api/apps/translation-gateway/docs/principios-de-correcao.md).
2. No módulo `api/apps/translation-gateway`, reproduza a seção **Isolamento
   de contornos antes da releitura** do [relatório visual](api/apps/translation-gateway/docs/rendering/visual-regression.md).
   Comece por `scripts/regression/line_contours.py`, `test_line_contours.py`
   e `evaluate_geometry.py`. Compare a leitura direta com os modos
   `contours` e `both`. Os modelos locais são dependências opcionais.
3. Teste contatos reais e controles negativos. Meça acertos, perdas e
   abstenções por modelo. Inspecione visualmente as diferenças. Reserve
   exemplos inéditos para verificar se a regra generaliza. Os 35 recortes
   atuais já foram usados para ajustar hipóteses.
4. Mantenha o experimento fora da produção até demonstrar ganho sem apagar
   letras. Não ajuste regras por obra, texto ou página. Não altere os dados
   congelados para fazer os testes passarem. Não use APIs pagas nesta etapa.

## Referências de comparação

| Medição | Resultado |
|---|---|
| 50 páginas congeladas | 494 regiões, 385 de texto, 4 ausências e 0 fontes pequenas |
| Prova revisada das páginas 4 e 6 | 40 regiões de texto, 0 ausências e 0 fontes pequenas |
| EasyOCR com isolamento | 10/35 acertos, incluindo 1/11 manuscritos |
| Manga Image Translator de 48 px com isolamento | 22/35 acertos, incluindo 3/11 manuscritos |

As ausências congeladas estão em Ubunchu! p04, índice 19, e p06, índices
8, 12 e 15. A prova revisada usa seleção de acepção e segmentação com
traduções de teste. Ela não comprova recuperação automática de ponta a
ponta. Uma nota da p04 omitida pelo OCR coube com transcrição manual.
O contador de ausências não detecta texto que nunca entrou no manifesto.

## Verificação

Na raiz, use Python 3.11 ou superior com NumPy, Pillow e OpenCV. Para o
replay Java, use JDK 25 e o Maven Wrapper. O teste visual padrão simula o
fundo pela mediana da borda. Guarde as saídas de cada execução separadamente.

```bash
python3 -m unittest discover -s api/apps/translation-gateway/scripts/regression
(
  set -e
  cd api
  out="$(mktemp -d)"
  mkdir "$out/congelado" "$out/revisado"
  echo "$out"
  DUMP_VISUAL="$out/congelado" DUMP_REVISED="$out/revisado" ./mvnw \
    -pl apps/translation-gateway -am test \
    -Dtest=CorpusOcrReplayTest,RealPageRegressionTest,RevisedInputsRenderTest \
    -Dsurefire.failIfNoSpecifiedTests=false
  python3 apps/translation-gateway/scripts/regression/gallery.py "$out/congelado"
)
```

Depois do OCR, revise resíduos de tinta, efeitos e contornos, compare com
o LaMa local e valide traduções reais somente após conferir autorização,
saldo e estimativa de custo por interação. A [cota do gateway](api/apps/translation-gateway/docs/gcp-budget.md)
é uma reserva estimada de R$ 100 por mês por banco compartilhado. Não
garante o total faturado na conta do Google Cloud.
