import assert from 'node:assert/strict';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';

import { checkMarkdownLinks } from './check-links.mjs';

test('verifica destinos locais, âncoras e codificação', t => {
    const root = mkdtempSync(join(tmpdir(), 'toonlira-doc-links-'));
    t.after(() => rmSync(root, { recursive: true, force: true }));
    writeFileSync(join(root, 'Guia local.md'), '# Seção prática\n\n# Seção prática\n\n<a id="explicit"></a>\n');
    writeFileSync(join(root, 'README.md'), [
        '# Entrada',
        '[válido](<Guia local.md#seção-prática-1>) [explícito](Guia%20local.md#explicit) [mesmo arquivo](#entrada)',
        '[arquivo ausente](absent.md) [âncora ausente](Guia%20local.md#typo) [inválido](%ZZ)',
        '[externo](https://example.invalid/docs)',
        '```md',
        '[exemplo](missing.md)',
        '```',
    ].join('\n'));

    assert.deepEqual(checkMarkdownLinks(root, ['README.md']), [
        'README.md:3: destino ausente (absent.md)',
        'README.md:3: âncora ausente (Guia%20local.md#typo)',
        'README.md:3: codificação de URL inválida (%ZZ)',
    ]);
});
