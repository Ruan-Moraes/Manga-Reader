import { describe, it, expect } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardPublishers from '../DashboardPublishers';

const wrap = <T,>(data: T) => ({ success: true, data });
const wrapPage = <T,>(content: T[]) =>
    wrap({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1, last: true });

describe('DashboardPublishers — CRUD completo com modais e confirmação por ID', () => {
    it('lista, cadastra, edita e exclui editora digitando o ID', async () => {
        const user = userEvent.setup();
        let publishers = [
            { id: 20, name: 'Shueisha', slug: 'shueisha', country: 'JP', website: 'https://shueisha.co.jp', aliases: [] },
        ];

        server.use(
            http.get(`*${API_URLS.PUBLISHERS}`, () => HttpResponse.json(wrapPage(publishers))),
            http.post(`*${API_URLS.ADMIN_PUBLISHERS}`, async ({ request }) => {
                const body = (await request.json()) as { name: string; country?: string };
                const created = { id: 21, name: body.name, slug: 'kodansha', country: body.country ?? 'JP', website: '', aliases: [] };
                publishers = [...publishers, created];
                return HttpResponse.json(wrap(created), { status: 201 });
            }),
            http.put(`*${API_URLS.ADMIN_PUBLISHERS}/:id`, async ({ params, request }) => {
                const id = Number(params.id);
                const body = (await request.json()) as { name: string };
                publishers = publishers.map(p => (p.id === id ? { ...p, name: body.name } : p));
                return HttpResponse.json(wrap(publishers.find(p => p.id === id)));
            }),
            http.delete(`*${API_URLS.ADMIN_PUBLISHERS}/:id`, ({ params }) => {
                const id = Number(params.id);
                publishers = publishers.filter(p => p.id !== id);
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardPublishers />);

        expect(await screen.findByText('Shueisha')).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: /nova editora/i }));
        const dialog = screen.getByRole('dialog');
        const nameInput = dialog.querySelector('input') as HTMLInputElement;
        await user.type(nameInput, 'Kodansha');
        await user.click(screen.getByRole('button', { name: /criar/i }));

        expect(await screen.findByText('Kodansha')).toBeInTheDocument();

        await user.click(screen.getByText('Shueisha'));
        const editInput = screen.getByRole('dialog').querySelector('input') as HTMLInputElement;
        await user.clear(editInput);
        await user.type(editInput, 'Shueisha Inc.');
        await user.click(screen.getByRole('button', { name: /salvar/i }));

        expect(await screen.findByText('Shueisha Inc.')).toBeInTheDocument();

        const deleteButtons = screen.getAllByRole('button', { name: /excluir/i });
        await user.click(deleteButtons[0]);
        await user.type(screen.getByPlaceholderText('20'), '20');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(screen.queryByText('Shueisha Inc.')).not.toBeInTheDocument();
        });
    });
});
