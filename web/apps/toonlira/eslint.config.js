import js from '@eslint/js';
import globals from 'globals';
import reactHooks from 'eslint-plugin-react-hooks';
import reactRefresh from 'eslint-plugin-react-refresh';
import tseslint from 'typescript-eslint';

export default tseslint.config(
    {
        // 1. Configurações para ignorar arquivos (aplica-se a todos)
        ignores: ['dist', 'node_modules', 'playwright-report', 'test-results', 'blob-report'],
    },

    // 2. Regras ESLint recomendadas gerais (aplica-se a todos os arquivos lintados por padrão)
    js.configs.recommended,

    {
        files: ['**/*.{ts,tsx}'],
        extends: [...tseslint.configs.recommended],
        rules: {
            '@typescript-eslint/no-unused-vars': ['error', { argsIgnorePattern: '^_', ignoreRestSiblings: true }],
        },
    },

    // 4. Configuração para regras de React e outras regras gerais (aplica-se a todos os arquivos de código, TS/TSX/JS/JSX)
    // Este bloco não terá parserOptions.project, evitando o erro para arquivos JS e o próprio eslint.config.js
    {
        files: ['**/*.{ts,tsx,js,jsx}'],
        languageOptions: {
            ecmaVersion: 2020,
            globals: {
                ...globals.browser,
            },
            // Não defina 'parser' ou 'parserOptions.project' aqui!
            // Para arquivos JS/JSX, o ESLint usará o parser padrão.
            // Para arquivos TS/TSX, o bloco anterior já configurou o parser TS.
        },
        plugins: {
            'react-hooks': reactHooks,
            'react-refresh': reactRefresh,
        },
        rules: {
            ...reactHooks.configs.recommended.rules,
            'react-refresh/only-export-components': ['warn', { allowConstantExport: true }],
            'no-console': 'warn',
            'no-restricted-syntax': [
                'error',
                {
                    selector: 'Literal[value=/\\p{Emoji_Presentation}/u]',
                    message: 'Use ilustrações chibi de /illustrations/, não emoji.',
                },
            ],
        },
    },

    {
        files: ['playwright.config.ts', 'e2e/**/*.ts'],
        languageOptions: {
            globals: {
                ...globals.node,
                ...globals.browser,
            },
        },
        rules: {
            'react-hooks/rules-of-hooks': 'off',
            'react-refresh/only-export-components': 'off',
        },
    },
);
