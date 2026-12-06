# Evidência do rebrand Toonlira — 2026-09-08

Resultados registrados naquela revisão. Os comandos refletem a localização
atual dos scripts após a movimentação para `scripts/brand/`.

- `node --test scripts/brand/tests/brand.test.mjs`: pass na raiz do monorepo.
- `node scripts/brand/brand.mjs generate --check`: pass na raiz do monorepo.
- `node scripts/brand/brand.mjs rebrand --check`: pass na raiz do monorepo.
- `app.json`: nome, slug, scheme e identificadores nativos Toonlira conferidos.
- Persistência local usa banco, SecureStore e diretórios privados Toonlira sem
  migração da marca anterior, conforme decisão aprovada.
- Locales pt-BR, en-US e es-ES passam no teste de paridade do mobile.

Naquela revisão, o gate funcional foi satisfeito; a promoção para `implemented`
ficou pendente do `format:check`. Consulte o [registry](../../../registry.md)
para o estado declarado da entrega.
