import { describe, it, expect, vi } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { renderWithProviders } from '@/test/helpers/renderWithProviders';

import ConfirmDeleteWithIdModal from '../ConfirmDeleteWithIdModal';

describe('ConfirmDeleteWithIdModal', () => {
    it('mantém exclusão travada até digitar o ID exato e confirma ao digitar corretamente', async () => {
        const user = userEvent.setup();
        const onConfirm = vi.fn();
        const onClose = vi.fn();

        renderWithProviders(
            <ConfirmDeleteWithIdModal
                isOpen
                onClose={onClose}
                onConfirm={onConfirm}
                entityId="entity-42"
                title="Excluir registro"
                message="Esta ação não pode ser desfeita."
                isSubmitting={false}
            />,
        );

        const deleteBtn = screen.getByRole('button', { name: /excluir/i });
        expect(deleteBtn).toBeDisabled();

        const input = screen.getByPlaceholderText('entity-42');
        await user.type(input, 'entity-41');
        expect(deleteBtn).toBeDisabled();

        await user.clear(input);
        await user.type(input, 'entity-42');
        expect(deleteBtn).toBeEnabled();

        await user.click(deleteBtn);
        expect(onConfirm).toHaveBeenCalledTimes(1);

        await user.click(screen.getByRole('button', { name: /cancelar/i }));
        expect(onClose).toHaveBeenCalledTimes(1);
    });
});
