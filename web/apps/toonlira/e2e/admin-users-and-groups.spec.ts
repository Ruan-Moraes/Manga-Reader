import { expect, test } from '@playwright/test';

import { installAdminMockApi } from './fixtures/adminMockApi';

test.describe('Painel Admin — Usuários e Grupos', () => {
    test('Usuários: abre detalhes, altera role, bane e exclui digitando o ID', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        await page.goto('/dashboard/users');
        await expect(page.getByText('Casca Membro').first()).toBeVisible();

        // Abre modal de detalhes clicando em Editar usuário e altera role para MODERATOR
        await page.getByRole('button', { name: /editar usuário/i }).first().click();
        const detailDialog = page.locator('dialog[open]');
        await expect(detailDialog).toBeVisible();
        await detailDialog.getByRole('button', { name: /alterar role/i }).click();

        const roleDialog = page.locator('dialog[open]').last();
        await expect(roleDialog).toBeVisible();
        const saveRoleBtn = roleDialog.getByRole('button', { name: /salvar/i });
        await expect(saveRoleBtn).toBeDisabled();
        await roleDialog.getByRole('combobox').click();
        await page.getByRole('menuitem', { name: /moderador/i }).click();
        await expect(saveRoleBtn).toBeEnabled();
        await saveRoleBtn.click();
        await expect.poll(() => admin.users.find(u => u.id === 'usr-1')?.role).toBe('MODERATOR');

        // Bane usuário com motivo obrigatório a partir do modal de detalhes
        await page.getByRole('button', { name: /editar usuário/i }).first().click();
        await page.locator('dialog[open]').getByRole('button', { name: /banir/i }).click();
        const banDialog = page.locator('dialog[open]').last();
        const confirmBanBtn = banDialog.getByRole('button', { name: /confirmar ban/i });
        await expect(confirmBanBtn).toBeDisabled();
        await banDialog.getByRole('textbox').fill('Comportamento abusivo');
        await expect(confirmBanBtn).toBeEnabled();
        await confirmBanBtn.click();
        await expect.poll(() => admin.users.find(u => u.id === 'usr-1')?.banned).toBe(true);

        // Exclui usuário digitando o ID exato
        await page.getByRole('button', { name: /excluir usuário/i }).first().click();
        const deleteDialog = page.locator('dialog[open]');
        const deleteBtn = deleteDialog.getByRole('button', { name: /excluir/i }).last();
        await expect(deleteBtn).toBeDisabled();
        await deleteDialog.getByPlaceholder('usr-1').fill('usr-1');
        await expect(deleteBtn).toBeEnabled();
        await deleteBtn.click();
        await expect.poll(() => admin.users.some(u => u.id === 'usr-1')).toBe(false);
    });

    test('Detalhe de Usuário e Grupo: carrega página de detalhe, edita grupo e exclui na listagem', async ({ page }) => {
        const { admin } = await installAdminMockApi(page, { authenticated: true, role: 'ADMIN' });

        // Detalhe do usuário
        await page.goto('/dashboard/users/usr-1');
        await expect(page.getByText('Casca Membro').first()).toBeVisible();

        // Detalhe do grupo + edição via GroupFormModal
        await page.goto('/dashboard/groups/grp-1');
        await expect(page.getByText('Falcão Scans').first()).toBeVisible();
        await page.getByRole('button', { name: /editar/i }).first().click();
        const editDialog = page.locator('dialog[open]');
        await expect(editDialog).toBeVisible();
        const nameInput = editDialog.locator('input').first();
        await nameInput.fill('Falcão Scans Editado');
        await editDialog.getByRole('button', { name: /salvar/i }).click();
        await expect.poll(() => admin.groups[0].name).toBe('Falcão Scans Editado');

        // Listagem de grupos + exclusão digitando ID
        await page.goto('/dashboard/groups');
        await expect(page.getByText('Falcão Scans Editado').first()).toBeVisible();
        await page.getByRole('button', { name: /excluir grupo/i }).first().click();
        const delDialog = page.locator('dialog[open]');
        await delDialog.getByPlaceholder('grp-1').fill('grp-1');
        await delDialog.getByRole('button', { name: /excluir/i }).last().click();
        await expect.poll(() => admin.groups.length).toBe(0);
    });
});
