import { expect, test } from '@playwright/test';

import { installMockApi } from './fixtures/mockApi';

test.describe('Autenticação & Sessão (DT-02)', () => {
    test('redireciona rota protegida para /login e autentica com retorno automático', async ({ page }) => {
        await installMockApi(page, { authenticated: false });

        await page.goto('/library');
        await expect(page).toHaveURL(/\/login$/);

        const loginForm = page.locator('main form');

        // Submissão vazia aciona validação Zod
        await loginForm.locator('button[type="submit"]').click();
        await expect(loginForm.getByText(/e-mail|email|obrigat/i).first()).toBeVisible();

        // Preenche credenciais válidas e faz login
        await loginForm.locator('input[type="email"]').fill('leitor@toonlira.com');
        await loginForm.locator('input[type="password"]').fill('123456');
        await loginForm.locator('button[type="submit"]').click();

        // Redireciona de volta para a rota protegida /library
        await expect(page).toHaveURL(/\/library$/);
        await expect(page.getByText('Berserk')).toBeVisible();
    });

    test('executa refresh silencioso em 401 (AUTH_TOKEN_EXPIRED) e permite logout pelo menu do usuário', async ({ page }) => {
        const api = await installMockApi(page, { authenticated: true });
        api.state.expireNextLibraryRequest = true;

        await page.goto('/library');

        // A primeira chamada a /api/library retorna 401 AUTH_TOKEN_EXPIRED,
        // dispara POST /api/auth/refresh e repete a listagem com sucesso
        await expect(page.getByText('Berserk')).toBeVisible();
        expect(api.state.refreshCount).toBe(1);

        // Abre dropdown da conta no header e executa logout
        await page.getByRole('button', { name: /Leitor E2E/i }).first().click();
        await page.getByRole('menuitem', { name: /sair/i }).click();

        await expect.poll(() => api.state.logoutCount).toBe(1);
    });
});
