import { describe, it, expect } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardAuthors from '../DashboardAuthors';

const wrap = <T,>(data: T) => ({ success: true, data });
const wrapPage = <T,>(content: T[]) =>
    wrap({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1, last: true });

describe('DashboardAuthors — CRUD completo com modais e confirmação por ID', () => {
    it('lista, cadastra, edita e exclui autor digitando o ID', async () => {
        const user = userEvent.setup();
        let authors = [
            { id: 10, name: 'Kentaro Miura', slug: 'kentaro-miura', nationality: 'JP', aliases: [] },
        ];

        server.use(
            http.get(`*${API_URLS.AUTHORS}`, ({ request }) => {
                const q = (new URL(request.url).searchParams.get('q') ?? '').toLowerCase();
                const filtered = q ? authors.filter(a => a.name.toLowerCase().includes(q)) : authors;
                return HttpResponse.json(wrapPage(filtered));
            }),
            http.post(`*${API_URLS.ADMIN_AUTHORS}`, async ({ request }) => {
                const body = (await request.json()) as { name: string; nationality?: string };
                const created = { id: 11, name: body.name, slug: 'takehiko-inoue', nationality: body.nationality ?? 'JP', aliases: [] };
                authors = [...authors, created];
                return HttpResponse.json(wrap(created), { status: 201 });
            }),
            http.put(`*${API_URLS.ADMIN_AUTHORS}/:id`, async ({ params, request }) => {
                const id = Number(params.id);
                const body = (await request.json()) as { name: string };
                authors = authors.map(a => (a.id === id ? { ...a, name: body.name } : a));
                return HttpResponse.json(wrap(authors.find(a => a.id === id)));
            }),
            http.delete(`*${API_URLS.ADMIN_AUTHORS}/:id`, ({ params }) => {
                const id = Number(params.id);
                authors = authors.filter(a => a.id !== id);
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardAuthors />);

        expect(await screen.findByText('Kentaro Miura')).toBeInTheDocument();

        // Abrir modal de cadastro e criar novo autor
        await user.click(screen.getByRole('button', { name: /novo autor/i }));
        const dialog = screen.getByRole('dialog');
        const nameInput = dialog.querySelector('input') as HTMLInputElement;
        await user.type(nameInput, 'Takehiko Inoue');
        await user.click(screen.getByRole('button', { name: /criar/i }));

        expect(await screen.findByText('Takehiko Inoue')).toBeInTheDocument();

        // Editar autor clicando na linha
        await user.click(screen.getByText('Kentaro Miura'));
        const editDialog = screen.getByRole('dialog');
        const editInput = editDialog.querySelector('input') as HTMLInputElement;
        expect(editInput.value).toBe('Kentaro Miura');
        await user.clear(editInput);
        await user.type(editInput, 'Kentaro Miura Sensei');
        await user.click(screen.getByRole('button', { name: /salvar/i }));

        expect(await screen.findByText('Kentaro Miura Sensei')).toBeInTheDocument();

        // Excluir via ConfirmDeleteWithIdModal
        const deleteButtons = screen.getAllByRole('button', { name: /excluir/i });
        await user.click(deleteButtons[0]);

        const idInput = screen.getByPlaceholderText('10');
        await user.type(idInput, '10');
        const confirmBtn = screen.getAllByRole('button', { name: /excluir/i }).at(-1)!;
        await user.click(confirmBtn);

        await waitFor(() => {
            expect(screen.queryByText('Kentaro Miura Sensei')).not.toBeInTheDocument();
        });
    });
});
