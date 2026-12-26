import { expect, test } from '@playwright/test';

import { installMockApi } from './fixtures/mockApi';

test.describe('Biblioteca e Perfil do Usuário (DT-02 / DT-48)', () => {
    test('filtra listas na biblioteca, inspeciona aba de grupos seguidos no perfil e edita bio', async ({ page }) => {
        const api = await installMockApi(page, { authenticated: true });

        // 1. Biblioteca do usuário (/library)
        await page.goto('/library');
        await expect(page.getByText('Berserk')).toBeVisible();
        await expect(page.getByText('Vagabond')).toBeVisible();

        await page.getByRole('tab', { name: /concluídas/i }).click();
        await expect(page.getByText('Vagabond')).toBeVisible();

        // 2. Perfil próprio (/profile) + aba Grupos seguidos (DT-48)
        await page.goto('/profile');
        await expect(page.getByRole('heading', { name: /Leitor E2E/i })).toBeVisible();
        await expect(page.getByText('@leitor_e2e')).toBeVisible();

        const groupsTab = page.getByRole('tab', { name: /grupos/i });
        await groupsTab.click();
        await expect(groupsTab).toHaveAttribute('aria-selected', 'true');
        await expect(page.getByText('Scan Eclipse')).toBeVisible();

        // 3. Abre modal de edição de perfil e atualiza bio com autosave (PATCH /api/users/me)
        await page.getByRole('button', { name: /editar perfil/i }).click();
        const bioTextarea = page.locator('textarea').first();
        await expect(bioTextarea).toBeVisible();
        await bioTextarea.fill('Bio atualizada via teste E2E Playwright.');

        await expect.poll(() => api.state.bio, { timeout: 5_000 }).toBe('Bio atualizada via teste E2E Playwright.');
    });
});
