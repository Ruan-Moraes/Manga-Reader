import { expect, test } from '@playwright/test';

import { installMockApi } from './fixtures/mockApi';

test.describe('Fórum da Comunidade & Threads Lazy-Load de Comentários (DT-02 / DT-50)', () => {
    test('lista tópicos reais, expande respostas aninhadas sob demanda e publica resposta', async ({ page }) => {
        await installMockApi(page, { authenticated: true });

        // 1. Feed do fórum (/forum)
        await page.goto('/forum');
        await expect(page.getByText('Análise do Arco da Era de Ouro').first()).toBeVisible();

        // 2. Detalhe do tópico (/forum/topic/topic-42) + lazy-load de respostas filhas
        await page.goto('/forum/topic/topic-42');
        await expect(page.getByRole('heading', { name: 'Análise do Arco da Era de Ouro' })).toBeVisible();
        await expect(page.getByText('Comentário raiz sobre o Eclipse.')).toBeVisible();
        await expect(page.getByText('Resposta aninhada carregada sob demanda via lazy-load!')).toHaveCount(0);

        await page.getByRole('button', { name: /ver 1 resposta/i }).click();
        await expect(page.getByText('Resposta aninhada carregada sob demanda via lazy-load!')).toBeVisible();

        // 3. Publica nova resposta no tópico
        await page.locator('.forum-reply-head').click();
        await page.locator('textarea.forum-md-editor').fill('Excelente análise sobre a Era de Ouro!');
        await page.getByRole('button', { name: /publicar resposta/i }).click();

        await expect(page.getByText('Excelente análise sobre a Era de Ouro!')).toBeVisible();
    });

    test('valida formulário RHF+Zod do criador de tópicos (/forum/new) e cria novo tópico', async ({ page }) => {
        const api = await installMockApi(page, { authenticated: true });

        await page.goto('/forum/new');

        // Submissão vazia aciona alertas Zod
        await page.getByRole('button', { name: /publicar tópico/i }).click();
        await expect(page.getByRole('alert').first()).toBeVisible();

        // Preenche campos válidos e publica
        await page.getByLabel(/^título/i).fill('Teoria sobre o Cavaleiro da Caveira');
        await page
            .getByLabel(/conteúdo/i)
            .fill('Uma investigação completa sobre a origem do Cavaleiro da Caveira e sua relação com Gaiseric.');
        await page.getByRole('button', { name: /publicar tópico/i }).click();

        await expect.poll(() => api.state.topics.some(t => t.title === 'Teoria sobre o Cavaleiro da Caveira')).toBe(true);
    });
});
