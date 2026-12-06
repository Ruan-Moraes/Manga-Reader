# runtime/

| Arquivo | Função |
| --- | --- |
| `gateway-runtime.test.mjs` | Verifica Java 25 no gateway, no Core, nos jobs e no `testing-support`, além dos parents Spring Boot do reactor e do gateway. |

Execute no módulo `api/apps/translation-gateway`:

```bash
node --test scripts/runtime/gateway-runtime.test.mjs
```
