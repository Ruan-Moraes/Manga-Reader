import { expect, test } from '@playwright/test';

import { installAdminMockApi } from './fixtures/adminMockApi';

test.describe('Painel Admin — RBAC e Visão Geral', () => {
    test('redireciona visitante não autenticado de /dashboard para /login', async ({ page }) => {
        await installAdminMockApi(page, { authenticated: false, role: 'MEMBER' });

        await page.goto('/dashboard');
        await expect(page).toHaveURL(/\/login$/);
    });

    test('bloqueia usuário MEMBER em /dashboard redirecionando para a home', async ({ page }) => {
        await installAdminMockApi(page, { authenticated: true, role: 'MEMBER' });

        await page.goto('/dashboard');
        await expect(page).toHaveURL(/\/$/);
    });

    test('permite MODERATOR em /dashboard/news e bloqueia em /dashboard/users', async ({ page }) => {
        await installAdminMockApi(page, { authenticated: true, role: 'MODERATOR' });

        await page.goto('/dashboard/news');
        await expect(page).toHaveURL(/\/dashboard\/news$/);
        await expect(page.getByText('Novo volume anunciado')).toBeVisible();

        await page.goto('/dashboard/users');
        await expect(page).toHaveURL(/\/$/);
    });

    test('renderiza Visão Geral e navegação lateral para ADMIN', async ({ page }) => {
        await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        await page.goto('/dashboard');
        await expect(page).toHaveURL(/\/dashboard$/);
        await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
        await expect(page.getByText('Berserk')).toBeVisible();

        // Navega pelo menu lateral para Usuários
        await page.getByRole('link', { name: /usuários/i }).first().click();
        await expect(page).toHaveURL(/\/dashboard\/users$/);
        await expect(page.getByText('Casca Membro').first()).toBeVisible();
    });
});
