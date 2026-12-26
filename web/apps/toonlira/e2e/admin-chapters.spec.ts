import { expect, test } from '@playwright/test';

import { installAdminMockApi } from './fixtures/adminMockApi';

test.describe('Painel Admin — Capítulos (Listagem, Modal, Detalhe e Analytics)', () => {
    test('lista capítulos, abre modal de cadastro, exclui por ID e navega para detalhe e analytics', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        await page.goto('/dashboard/chapters');
        await expect(page.getByText('O Espadachim Negro').first()).toBeVisible();
        await expect(page.getByText('A Marca do Sacrifício').first()).toBeVisible();

        // Abre modal de criação de capítulo e fecha
        await page.getByRole('button', { name: /novo/i }).first().click();
        const createDialog = page.locator('dialog[open]');
        await expect(createDialog).toBeVisible();
        await createDialog.getByRole('button', { name: /cancelar/i }).click();
        await expect(createDialog).toBeHidden();

        // Exclui o segundo capítulo digitando o ID
        await page.getByRole('button', { name: /excluir/i }).nth(1).click();
        const delDialog = page.locator('dialog[open]');
        await delDialog.getByPlaceholder('ch-102').fill('ch-102');
        await delDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.chapters.some(c => c.id === 'ch-102')).toBe(false);

        // Acessa página de detalhe do capítulo ch-101
        await page.goto('/dashboard/chapters/ch-101');
        await expect(page.getByText('O Espadachim Negro').first()).toBeVisible();

        // Acessa analytics de capítulos
        await page.goto('/dashboard/chapters/analytics');
        await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    });
});
