import { describe, it, expect, vi } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { renderWithProviders } from '@/test/helpers/renderWithProviders';

import BanUserModal from '../BanUserModal';
import ChangeRoleModal from '../ChangeRoleModal';

describe('BanUserModal & ChangeRoleModal', () => {
    it('BanUserModal exige motivo e envia banimento permanente (bannedUntil=null)', async () => {
        const user = userEvent.setup();
        const onConfirm = vi.fn();

        renderWithProviders(
            <BanUserModal
                isOpen
                onClose={vi.fn()}
                onConfirm={onConfirm}
                userName="Spammer"
                isSubmitting={false}
            />,
        );

        const confirmBtn = screen.getByRole('button', { name: /confirmar ban/i });
        expect(confirmBtn).toBeDisabled();

        await user.type(screen.getByRole('textbox'), 'Divulgação de spam');
        expect(confirmBtn).toBeEnabled();

        await user.click(confirmBtn);
        expect(onConfirm).toHaveBeenCalledWith('Divulgação de spam', null);
    });

    it('ChangeRoleModal exibe role atual e confirma mudança', async () => {
        const user = userEvent.setup();
        const onConfirm = vi.fn();

        renderWithProviders(
            <ChangeRoleModal
                isOpen
                onClose={vi.fn()}
                onConfirm={onConfirm}
                userName="Leitor"
                currentRole="MEMBER"
                isSubmitting={false}
            />,
        );

        const saveBtn = screen.getByRole('button', { name: /salvar/i });
        expect(saveBtn).toBeDisabled();

        await user.click(screen.getByRole('combobox'));
        await user.click(await screen.findByRole('menuitem', { name: /moderador/i }));
        expect(saveBtn).toBeEnabled();

        await user.click(saveBtn);
        expect(onConfirm).toHaveBeenCalledWith('MODERATOR');
    });
});
