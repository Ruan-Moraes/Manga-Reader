import { readdirSync, readFileSync } from 'node:fs';
import { dirname, relative, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import ts from 'typescript';

const sourceRoot = fileURLToPath(new URL('../../apps/toonlira/src', import.meta.url));
const layers = new Set(['pages', 'widgets', 'features', 'entities']);

function* sourceFiles(directory) {
    for (const entry of readdirSync(directory, { withFileTypes: true })) {
        const path = resolve(directory, entry.name);
        if (entry.isDirectory() && !['__tests__', 'test', 'mock'].includes(entry.name)) {
            yield* sourceFiles(path);
        } else if (entry.isFile() && /\.tsx?$/.test(path) && !/\.test\.tsx?$/.test(path)) {
            yield path;
        }
    }
}

for (const path of sourceFiles(sourceRoot)) {
    const from = relative(sourceRoot, path).split(sep);
    const source = ts.createSourceFile(path, readFileSync(path, 'utf8'), ts.ScriptTarget.Latest, true);

    for (const statement of source.statements) {
        if (!ts.isImportDeclaration(statement) && !ts.isExportDeclaration(statement)) continue;
        const module = statement.moduleSpecifier;
        if (!module || !ts.isStringLiteral(module)) continue;

        const specifier = module.text;
        const target = specifier.startsWith('.')
            ? relative(sourceRoot, resolve(dirname(path), specifier)).split(sep)
            : specifier.replace(/^@\/?/, '').split('/');
        const [layer, slice, segment] = target;
        if (!layers.has(layer) || !segment || (layer === from[0] && slice === from[1])) continue;
        if (layer === 'entities' && segment === '@x' && from[0] === 'entities' && target[3]?.replace(/\.tsx?$/, '') === from[1]) {
            continue;
        }
        const { line } = source.getLineAndCharacterOfPosition(module.getStart(source));
        process.stderr.write(`${from.join('/')}:${line + 1}: acesse ${specifier} pela API pública de @${layer}/${slice}.\n`);
        process.exitCode = 1;
    }
}
