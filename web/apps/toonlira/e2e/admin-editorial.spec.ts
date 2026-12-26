import { expect, test } from '@playwright/test';

import { installAdminMockApi } from './fixtures/adminMockApi';

test.describe('Painel Admin — Editorial (Notícias e Eventos)', () => {
    test('Notícias (como MODERATOR): lista, abre modal de cadastro e exclui digitando o ID', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'MODERATOR' });

        await page.goto('/dashboard/news');
        await expect(page.getByText('Novo volume anunciado').first()).toBeVisible();

        // Abre modal de criação de notícia
        await page.getByRole('button', { name: /^nova$/i }).click();
        const createDialog = page.locator('dialog[open]');
        await expect(createDialog).toBeVisible();
        await createDialog.getByRole('button', { name: /cancelar/i }).click();
        await expect(createDialog).toBeHidden();

        // Exclui notícia digitando o ID
        await page.getByRole('button', { name: /excluir/i }).first().click();
        const delDialog = page.locator('dialog[open]');
        await delDialog.getByPlaceholder('news-1').fill('news-1');
        await delDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.news.length).toBe(0);
    });

    test('Eventos (como ADMIN): lista, abre modal de cadastro e exclui digitando o ID', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        await page.goto('/dashboard/events');
        await expect(page.getByText('Anime Friends 2026').first()).toBeVisible();

        // Abre modal de criação de evento
        await page.getByRole('button', { name: /^novo$/i }).click();
        const createDialog = page.locator('dialog[open]');
        await expect(createDialog).toBeVisible();
        await createDialog.getByRole('button', { name: /cancelar/i }).click();
        await expect(createDialog).toBeHidden();

        // Exclui evento digitando o ID
        await page.getByRole('button', { name: /excluir/i }).first().click();
        const delDialog = page.locator('dialog[open]');
        await delDialog.getByPlaceholder('evt-1').fill('evt-1');
        await delDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.events.length).toBe(0);
    });
});
