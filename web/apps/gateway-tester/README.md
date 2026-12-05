# Gateway Tester

Interface de desenvolvimento para rodar e comparar traduções do Toonlira. A API de
identidade cria a instalação e a sessão. O processamento usa a resposta binária
direta do gateway v2.

## Executar

Configure e inicie o [Translation Gateway](../../../api/apps/translation-gateway/README.md#configuração-e-execução).
No workspace web, rode:

```bash
pnpm dev:gateway
```

Abra http://localhost:5175. O Vite encaminha `/api` para `http://localhost:8084`.
Para apontar a outro runtime, defina `GATEWAY_TESTER_TARGET` antes de iniciar o Vite.

- **Lote de arquivos** — crie uma instalação e uma sessão, escolha um par de
  idiomas anunciado pelo gateway e selecione páginas JPEG, PNG ou WebP. O tester
  processa uma página por vez e salva o WebP no destino escolhido. **Stop queue**
  deixa a página em curso terminar e mantém as seguintes aguardando. Se o
  destino já tiver um arquivo com o mesmo nome, o tester numera a nova saída.
  Uma falha de gravação pausa a fila. **Retry saving** reutiliza a imagem já
  recebida enquanto o painel estiver aberto.
- **Pipeline de validação** — selecione um capítulo do
  [corpus](corpus/README.md). O painel abre sua própria sessão e grava o
  manifesto, a imagem traduzida e o relatório em `corpus/runs/`.
- Processamento real exige que as capacidades da v2 estejam disponíveis e
  habilitadas. Cada página pode gerar chamadas pagas.

## Verificações

```bash
pnpm build:gateway
pnpm test:gateway
```
