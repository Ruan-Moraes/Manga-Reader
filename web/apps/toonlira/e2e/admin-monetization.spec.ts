import { expect, test } from '@playwright/test';

import { installAdminMockApi } from './fixtures/adminMockApi';

test.describe('Painel Admin — Monetização (Financeiro e Assinaturas)', () => {
    test('Financeiro: exibe resumo e pagamentos, abre modal de status e marca pagamento como FAILED por ID', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        await page.goto('/dashboard/financial');
        await expect(page.getByText('pay-1').first()).toBeVisible();

        // Abre modal de atualização de status
        await page.getByRole('button', { name: /atualizar status do pagamento/i }).first().click();
        const statusDialog = page.locator('dialog[open]');
        await expect(statusDialog).toBeVisible();
        await statusDialog.getByRole('button', { name: /cancelar/i }).click();
        await expect(statusDialog).toBeHidden();

        // Marca pagamento como FAILED digitando o ID
        await page.getByRole('button', { name: /marcar pagamento como falhou/i }).first().click();
        const failDialog = page.locator('dialog[open]');
        await failDialog.getByPlaceholder('pay-1').fill('pay-1');
        await failDialog.getByRole('button', { name: /excluir|confirmar|marcar/i }).last().click();
        await expect.poll(() => admin.payments[0].status).toBe('FAILED');
    });

    test('Assinaturas: alterna abas Assinaturas, Planos e Audit Log e revoga assinatura por ID', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        await page.goto('/dashboard/subscriptions');
        await expect(page.getByText('usr-1').first()).toBeVisible();

        // Revoga assinatura digitando o ID
        await page.getByRole('button', { name: /revogar/i }).first().click();
        const revokeDialog = page.locator('dialog[open]');
        await revokeDialog.getByPlaceholder('sub-1').fill('sub-1');
        await revokeDialog.getByRole('button', { name: /revogar|excluir|confirmar/i }).last().click();
        await expect.poll(() => admin.subscriptions[0].status).toBe('CANCELLED');

        // Aba Planos: exibe plano e abre modal de novo plano
        await page.getByRole('tab', { name: /planos/i }).click();
        await expect(page.getByText('Acesso completo sem anúncios').first()).toBeVisible();
        await page.getByRole('button', { name: /novo plano/i }).click();
        const planDialog = page.locator('dialog[open]');
        await expect(planDialog).toBeVisible();
        await planDialog.getByRole('button', { name: /cancelar/i }).click();

        // Aba Audit Log: consulta logs de sub-1
        await page.getByRole('tab', { name: /logs/i }).click();
        await page.locator('input').first().fill('sub-1');
        await expect(page.getByText(/assinatura concedida via painel admin/i)).toBeVisible();
    });
});
