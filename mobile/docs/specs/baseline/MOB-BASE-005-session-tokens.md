---
id: MOB-BASE-005
type: baseline
title: Sessão, armazenamento e rotação de tokens
status: observed
created: 2026-08-08
updated: 2026-08-09
supersedes: []
superseded_by: []
---

# MOB-BASE-005 — Sessão, armazenamento e rotação de tokens

## Contexto

Fotografia do estado Zustand, SecureStore, interceptors Axios e expiração de auth.

## Comportamento observado

### OBS-001 — Armazenamento sensível

Access e refresh tokens usam chaves separadas no Expo SecureStore. `setTokens` grava ambos e `clear` remove ambos.

### OBS-002 — Hidratação da sessão

A restauração controlada por `features/authenticate` marca `entities/session` como autenticada apenas quando encontra os dois tokens. A restauração não busca `/auth/me` e mantém `user` nulo.

### OBS-003 — Login e logout local

As transições da entity persistem tokens antes de publicar usuário/sessão autenticada. Saída limpa o SecureStore e zera usuário, tokens e flag; superfícies executam essa transição por `features/authenticate`.

### OBS-004 — Autorização de requests

Cada request lê o access token diretamente do SecureStore, não do snapshot de `entities/session`, e, quando presente, envia `Authorization: Bearer`.

### OBS-005 — Refresh single-flight

O primeiro 401 elegível chama `/api/auth/refresh` com refresh token no body. Outros 401 enquanto o refresh está ativo aguardam a mesma operação; sucesso persiste tokens rotacionados e repete os requests com o novo access token. O snapshot da entity não é sincronizado pelo interceptor.

### OBS-006 — Falha e expiração

401 de endpoint auth (exceto `/auth/me`) não tenta refresh. Falha de refresh rejeita a fila e notifica os listeners antes de tentar limpar os tokens. Uma rejeição do SecureStore não impede a notificação. O `SessionGate` responde executando a ação de expiração local de `features/authenticate` e retorna ao launcher mesmo se a limpeza rejeitar.

## Evidências

| Observação      | Código/teste/comando                                   | Resultado esperado                                |
| --------------- | ------------------------------------------------------ | ------------------------------------------------- |
| OBS-001–OBS-003 | `src/entities/session/model/__tests__/session.test.ts` | Restauração, início e encerramento verificados    |
| OBS-004–OBS-006 | `src/shared/api/__tests__/apiClient.test.ts`           | Headers, single-flight, retry e falha verificados |
| OBS-006         | `src/application/gates/__tests__/SessionGate.test.tsx` | Listener de expiração dispara logout              |

## Desconhecidos

- O comportamento em encerramento do app durante escrita de um dos tokens não é coberto.
- Não existe política aprovada para sessão offline futura.
- O `SessionGate` encerra a hidratação em `finally`, inclusive se a leitura do SecureStore rejeitar. A rejeição não possui aviso dedicado na interface.

## Conflitos com intenção futura

- O estado atual trata tokens armazenados como autenticação suficiente, mesmo sem usuário hidratado.

## Não garantias

- O mecanismo não é contrato para uma futura experiência guest/offline.
- Tempos de expiração pertencem à Core e não são especificados aqui.
- Operações sequenciais no SecureStore não possuem rollback transacional.
