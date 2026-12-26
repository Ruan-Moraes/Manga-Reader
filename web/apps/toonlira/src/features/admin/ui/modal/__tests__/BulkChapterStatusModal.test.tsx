import { describe, it, expect, vi } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { renderWithProviders } from '@/test/helpers/renderWithProviders';

import BulkChapterStatusModal from '../BulkChapterStatusModal';

describe('BulkChapterStatusModal', () => {
    it('fecha automaticamente em sucesso total e exibe relatório detalhado em falha parcial', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        const onConfirmSuccess = vi.fn().mockResolvedValue({ succeeded: ['ch-1', 'ch-2'], failed: [] });

        const { unmount } = renderWithProviders(
            <BulkChapterStatusModal
                isOpen
                onClose={onClose}
                count={2}
                isSubmitting={false}
                onConfirm={onConfirmSuccess}
            />,
        );

        await user.click(screen.getByRole('button', { name: /aplicar/i }));
        await waitFor(() => {
            expect(onConfirmSuccess).toHaveBeenCalledWith('published');
            expect(onClose).toHaveBeenCalledTimes(1);
        });
        unmount();

        const onClosePartial = vi.fn();
        const onConfirmPartial = vi.fn().mockResolvedValue({
            succeeded: ['ch-1'],
            failed: [{ id: 'ch-2-abcdef', error: { code: 'invalid_transition', from: 'draft', to: 'published' } }],
        });

        renderWithProviders(
            <BulkChapterStatusModal
                isOpen
                onClose={onClosePartial}
                count={2}
                isSubmitting={false}
                onConfirm={onConfirmPartial}
            />,
        );

        await user.click(screen.getByRole('button', { name: /aplicar/i }));
        expect(await screen.findByText('ch-2-abcde')).toBeInTheDocument();
        expect(onClosePartial).not.toHaveBeenCalled();

        await user.click(screen.getAllByRole('button', { name: /fechar/i }).at(-1)!);
        expect(onClosePartial).toHaveBeenCalledTimes(1);
    });
});
