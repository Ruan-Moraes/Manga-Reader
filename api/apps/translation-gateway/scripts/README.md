# Scripts do translation-gateway

Ferramentas locais de diagnóstico, validação, empacotamento e inicialização do
gateway. A suíte Node usa Node.js 22 e JDK. Os comandos de teste abaixo não
implantam serviços nem chamam provedores pagos.

| Pasta | Para que serve |
| --- | --- |
| [`ocr/`](ocr/README.md) | Avaliação offline de OCR: amostras, execução, diagnóstico, colunas, layout e calibração sintética. |
| [`native-image/`](native-image/README.md) | Preparo do pacote libwebp e do contexto de build das imagens nativas do worker (`Dockerfile.native`), atualização da base Ubuntu. |
| [`single-jre/`](single-jre/README.md) | Política, auditoria do rootfs e verificação de recibos do empacotamento single-JRE. |
| [`visual-review/`](visual-review/README.md) | Galeria HTML de revisão visual da renderização. |
| [`regression/`](../docs/rendering/visual-regression.md#portão-de-regressão-do-corpus) | Captura das entradas do portão de regressão do corpus (Vision congelado + detector + fixtures de render). |
| [`isolation/`](isolation/README.md) | Probe de isolamento do worker (Java), preparo da imagem do probe e checagem do perfil de recursos Terraform. |
| [`runtime/`](runtime/README.md) | Teste estrutural das versões Java/Boot do gateway versus o restante do reactor. |
| [`local/`](local/) | Launchers de desenvolvimento. O [guia da v2](../README.md#processar-páginas-com-provedores-google) descreve as condições e os custos do processamento com provedores reais. |

## Executar os testes

A partir de `api/apps/translation-gateway`:

```bash
node --test scripts/*/*.test.mjs          # todos os grupos
node --test scripts/ocr/*.test.mjs        # um grupo
```

## Convenções

- Arquivos `.mjs` seguem o Prettier padrão (`prettier --no-config`).
- Testes ficam ao lado do script (`nome.test.mjs`), usando `node:test`.
- Os caminhos relativos (`import.meta.url`) dependem da profundidade das pastas:
  ao mover um arquivo, ajuste também os `../` e os links nas `docs/`.
- Os scripts de empacotamento leem `native-image/Dockerfile.native` e
  `isolation/Dockerfile.isolation-probe`. O serviço `gateway` no Compose usa o
  [Dockerfile do ciclo anterior](../Dockerfile). A v2 usa o launcher indicado acima.
