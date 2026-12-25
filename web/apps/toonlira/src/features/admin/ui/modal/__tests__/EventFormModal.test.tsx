import { fireEvent, screen, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import { renderWithProviders } from '@/test/helpers/renderWithProviders';

import EventFormModal from '../EventFormModal';

describe('EventFormModal (DT-44)', () => {
    it('emits payload with titleI18n + dates on valid submit', async () => {
        const onSubmit = vi.fn();
        renderWithProviders(<EventFormModal isOpen onClose={() => {}} onSubmit={onSubmit} isSubmitting={false} />);

        const textboxes = screen.getAllByRole('textbox');
        fireEvent.change(textboxes[0], { target: { value: 'Anime Friends' } });

        const dateInputs = document.querySelectorAll('input[type="datetime-local"]');
        fireEvent.change(dateInputs[0], { target: { value: '2026-12-01T10:00' } });
        fireEvent.change(dateInputs[1], { target: { value: '2026-12-03T22:00' } });

        fireEvent.click(screen.getByText('Salvar'));

        await waitFor(() => {
            expect(onSubmit).toHaveBeenCalledTimes(1);
        });
        const call = onSubmit.mock.calls[0][0];
        expect(call.title).toEqual({ 'pt-BR': 'Anime Friends' });
        expect(call.startDate).toBe('2026-12-01T10:00');
        expect(call.endDate).toBe('2026-12-03T22:00');
    });

    it('bloqueia envio via Zod quando a data de término é anterior ao início', async () => {
        const onSubmit = vi.fn();
        renderWithProviders(<EventFormModal isOpen onClose={() => {}} onSubmit={onSubmit} isSubmitting={false} />);

        const textboxes = screen.getAllByRole('textbox');
        fireEvent.change(textboxes[0], { target: { value: 'Evento Inválido' } });

        const dateInputs = document.querySelectorAll('input[type="datetime-local"]');
        fireEvent.change(dateInputs[0], { target: { value: '2026-12-05T10:00' } });
        fireEvent.change(dateInputs[1], { target: { value: '2026-12-01T10:00' } });

        fireEvent.click(screen.getByText('Salvar'));

        expect(await screen.findByText(/posterior ao início/i)).toBeInTheDocument();
        expect(onSubmit).not.toHaveBeenCalled();
    });
});
