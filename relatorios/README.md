# Por onde retomar o Toonlira

Comece com uma meta pequena para o primeiro piloto. **Uma pessoa consegue encontrar uma obra, ler parte de um capítulo e continuar de onde parou depois de sair e entrar de novo?**

A auditoria da revisão [a4d89af5](https://github.com/Ruan-Moraes/Manga-Reader/commit/a4d89af59bbadf7889e77e4fb8b49664b20c6c1b) recomenda validar primeiro a leitura gratuita na web. A cobrança ainda era simulada e a tradução remota dependia de homologação.

## Primeira sessão de trabalho

1. Siga os guias da [API](../api/README.md) e da [web](../web/README.md) para preparar o ambiente de desenvolvimento.
2. Use uma conta de teste e uma obra com pelo menos duas páginas. Busque a obra, salve na biblioteca, abra o capítulo e avance até a segunda página.
3. Saia da conta, entre novamente e reabra a obra pela biblioteca. Confira se a obra continua salva e se o leitor retoma a página correta.
4. Se algo falhar, registre o primeiro passo que falhou, a revisão testada, o resultado esperado e o observado. Use o [mapa de telas](a4d89af5/telas.csv) e as [rotas da API](a4d89af5/rotas.csv) para localizar o código.
5. Se o percurso passar, siga para os critérios de saída do [plano de execução](a4d89af5/Relatorio.md#4-plano-de-execução-por-dependência). Confirme que a cobrança simulada está bloqueada antes de convidar usuários.

## Onde consultar cada assunto

| Para entender | Consulte |
|---|---|
| O estado de cada parte do produto | [Diagnóstico completo](a4d89af5/Relatorio.md) |
| Quais falhas foram reproduzidas | [Verificações](a4d89af5/verificacoes.txt) e [testes Java](a4d89af5/testes-java.csv) |
| O que falta verificar no aplicativo | [Especificações mobile](a4d89af5/mobile.csv) |
| Como a web se conecta à API | [Correspondência de URLs](a4d89af5/web-api.csv) |
| Onde estão os arquivos | [Inventário do repositório](a4d89af5/arquivos.csv) |
| Como corrigir os caminhos das páginas legais | [Patch opcional testado em cópia separada](a4d89af5/caminhos-legais.patch) |

Os anexos registram a revisão auditada. Para consultar pendências atuais, veja [dívidas técnicas](../docs/tech-debt.md). Guarde auditorias futuras em outra pasta identificada pelo commit analisado para comparar resultados.
