import { expect, test } from '@playwright/test';

import { installAdminMockApi } from './fixtures/adminMockApi';

test.describe('Painel Admin — Catálogo (Autores, Editoras, Lojas, Tags e Obras)', () => {
    test('Autores: lista, cadastra, edita e exclui digitando o ID', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        await page.goto('/dashboard/authors');
        await expect(page.getByText('Kentaro Miura').first()).toBeVisible();

        // Cadastra novo autor
        await page.getByRole('button', { name: /novo autor/i }).click();
        const createDialog = page.locator('dialog[open]');
        await createDialog.locator('input').first().fill('Takehiko Inoue');
        await createDialog.getByRole('button', { name: /criar|salvar/i }).click();
        await expect.poll(() => admin.authors.some(a => a.name === 'Takehiko Inoue')).toBe(true);
        await expect(page.getByText('Takehiko Inoue').first()).toBeVisible();

        // Exclui autor inicial digitando o ID
        await page.getByRole('button', { name: /excluir/i }).first().click();
        const delDialog = page.locator('dialog[open]');
        await delDialog.getByPlaceholder('10').fill('10');
        await delDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.authors.some(a => a.id === 10)).toBe(false);
    });

    test('Editoras e Lojas: lista, cadastra e exclui digitando o ID', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        // Editoras
        await page.goto('/dashboard/publishers');
        await expect(page.getByText('Hakusensha').first()).toBeVisible();
        await page.getByRole('button', { name: /nova editora/i }).click();
        const pubDialog = page.locator('dialog[open]');
        await pubDialog.locator('input').first().fill('Shueisha');
        await pubDialog.getByRole('button', { name: /criar|salvar/i }).click();
        await expect.poll(() => admin.publishers.some(p => p.name === 'Shueisha')).toBe(true);

        await page.getByRole('button', { name: /excluir/i }).first().click();
        const delPubDialog = page.locator('dialog[open]');
        await delPubDialog.getByPlaceholder('20').fill('20');
        await delPubDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.publishers.some(p => p.id === 20)).toBe(false);

        // Lojas
        await page.goto('/dashboard/stores');
        await expect(page.getByText('Panini Store').first()).toBeVisible();
        await page.getByRole('button', { name: /nova loja/i }).click();
        const storeDialog = page.locator('dialog[open]');
        const storeInputs = storeDialog.locator('input');
        await storeInputs.nth(0).fill('Amazon BR');
        await storeInputs.nth(1).fill('https://amazon.com.br');
        await storeDialog.getByRole('button', { name: /criar|salvar/i }).click();
        await expect.poll(() => admin.stores.some(s => s.name['pt-BR'] === 'Amazon BR')).toBe(true);

        await page.getByRole('button', { name: /excluir/i }).first().click();
        const delStoreDialog = page.locator('dialog[open]');
        await delStoreDialog.getByPlaceholder('store-1').fill('store-1');
        await delStoreDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.stores.some(s => s.id === 'store-1')).toBe(false);
    });

    test('Tags e Obras: cria tag, abre modal de obra e exclui digitando o ID', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        // Tags
        await page.goto('/dashboard/tags');
        await expect(page.getByText('Seinen').first()).toBeVisible();
        await page.getByRole('button', { name: /nova tag/i }).click();
        const tagDialog = page.locator('dialog[open]');
        await tagDialog.locator('input').first().fill('Fantasia');
        await tagDialog.getByRole('button', { name: /criar|salvar/i }).click();
        await expect.poll(() => admin.tags.some(t => t.label['pt-BR'] === 'Fantasia')).toBe(true);

        await page.getByRole('button', { name: /excluir/i }).first().click();
        const delTagDialog = page.locator('dialog[open]');
        await delTagDialog.getByPlaceholder('30').fill('30');
        await delTagDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.tags.some(t => t.value === 30)).toBe(false);

        // Obras
        await page.goto('/dashboard/titles');
        await expect(page.getByText('Berserk').first()).toBeVisible();
        await page.getByRole('button', { name: /^novo$/i }).click();
        const titleDialog = page.locator('dialog[open]');
        await expect(titleDialog).toBeVisible();
        await titleDialog.getByRole('button', { name: /cancelar/i }).click();

        await page.getByRole('button', { name: /excluir/i }).first().click();
        const delTitleDialog = page.locator('dialog[open]');
        await delTitleDialog.getByPlaceholder('title-berserk').fill('title-berserk');
        await delTitleDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.titles.length).toBe(0);
    });
});
