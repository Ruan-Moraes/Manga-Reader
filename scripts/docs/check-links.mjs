import { execFileSync } from 'node:child_process';
import { existsSync, readFileSync, statSync } from 'node:fs';
import { dirname, extname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../..', import.meta.url));
const inlineLink = /!?\[[^\]\n]+\]\(\s*(?:<([^>\n]+)>|([^\s)]+))(?:\s+(?:"[^"]*"|'[^']*'))?\s*\)/g;

function markdownLines(content) {
    let fence;
    return content.split('\n').map(line => {
        const marker = line.match(/^ {0,3}(`{3,}|~{3,})/);
        if (marker && !fence) {
            fence = marker[1];
            return '';
        }
        if (fence && marker?.[1][0] === fence[0] && marker[1].length >= fence.length) {
            fence = undefined;
            return '';
        }
        return fence ? '' : line;
    });
}

function anchors(lines) {
    const counts = new Map();
    const result = new Set();
    for (const [index, line] of lines.entries()) {
        for (const match of line.matchAll(/<(?:a|[^\s>]+)\b[^>]*\b(?:id|name)=["']([^"']+)["']/gi)) {
            result.add(match[1]);
        }
        const heading = line.match(/^ {0,3}#{1,6}\s+(.+?)\s*#*\s*$/)?.[1]
            ?? (/^ {0,3}(?:=+|-+)\s*$/.test(lines[index + 1] ?? '') && line.trim() ? line.trim() : undefined);
        if (!heading) continue;
        const slug = heading
            .replace(/\[([^\]]+)\]\([^)]+\)/g, '$1')
            .replace(/<[^>]+>/g, '')
            .toLowerCase()
            .replace(/[^\p{L}\p{M}\p{N}_ -]/gu, '')
            .replaceAll(' ', '-');
        const occurrence = counts.get(slug) ?? 0;
        counts.set(slug, occurrence + 1);
        result.add(occurrence === 0 ? slug : `${slug}-${occurrence}`);
    }
    return result;
}

export function checkMarkdownLinks(repoRoot, files) {
    const errors = [];
    const documents = new Map();
    const readMarkdown = path => {
        if (!documents.has(path)) {
            const lines = markdownLines(readFileSync(path, 'utf8'));
            documents.set(path, { lines, anchors: anchors(lines) });
        }
        return documents.get(path);
    };

    for (const path of files) {
        const source = resolve(repoRoot, path);
        if (!existsSync(source)) continue;
        const { lines } = readMarkdown(source);
        for (const [index, line] of lines.entries()) {
            for (const match of line.matchAll(inlineLink)) {
                const target = match[1] ?? match[2];
                if (/^(?:[a-z][a-z\d+.-]*:|\/\/)/i.test(target)) continue;
                const [file, fragment] = target.split('#', 2);
                try {
                    const pathname = decodeURIComponent(file.split('?', 1)[0]);
                    const destination = pathname.startsWith('/')
                        ? resolve(repoRoot, pathname.slice(1))
                        : pathname ? resolve(dirname(source), pathname) : source;
                    if (!existsSync(destination)) {
                        errors.push(`${path}:${index + 1}: destino ausente (${target})`);
                    } else if (fragment && extname(destination).toLowerCase() === '.md' && statSync(destination).isFile()
                        && !readMarkdown(destination).anchors.has(decodeURIComponent(fragment))) {
                        errors.push(`${path}:${index + 1}: âncora ausente (${target})`);
                    }
                } catch (error) {
                    if (!(error instanceof URIError)) throw error;
                    errors.push(`${path}:${index + 1}: codificação de URL inválida (${target})`);
                }
            }
        }
    }
    return errors;
}

export function runLinkCheck(scope = '.') {
    const paths = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard', '--', scope], { cwd: root })
        .toString()
        .split('\0');
    const files = [...new Set(paths)].filter(path => extname(path).toLowerCase() === '.md');
    const errors = checkMarkdownLinks(root, files);
    if (errors.length) {
        process.stderr.write(`${errors.join('\n')}\n`);
        process.exitCode = 1;
    } else {
        process.stdout.write(`Links verificados em ${files.length} caminhos Markdown.\n`);
    }
}

if (process.argv[1] && fileURLToPath(import.meta.url) === resolve(process.argv[1])) {
    runLinkCheck();
}
