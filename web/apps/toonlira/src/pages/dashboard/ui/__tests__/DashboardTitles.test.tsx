import { describe, it, expect } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardTitles from '../DashboardTitles';

const wrap = <T,>(data: T) => ({ success: true, data });
const wrapPage = <T,>(content: T[]) =>
    wrap({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1, last: true });

describe('DashboardTitles — listagem, modal de criação/edição e exclusão por ID', () => {
    it('lista obras, abre modal de cadastro/edição e exclui obra com confirmação por ID', async () => {
        const user = userEvent.setup();
        let titles = [
            {
                id: 'title-99',
                name: { 'pt-BR': 'Berserk' },
                synopsis: { 'pt-BR': 'Fantasia sombria' },
                type: 'MANGA',
                status: 'ONGOING',
                genres: [],
                chaptersCount: 370,
                adult: false,
                createdAt: '2026-01-01T00:00:00Z',
                authors: [],
                publishers: [],
                stores: [],
            },
        ];

        server.use(
            http.get(`*${API_URLS.ADMIN_TITLES}`, () => HttpResponse.json(wrapPage(titles))),
            http.get(`*${API_URLS.ADMIN_TITLES}/:id`, ({ params }) => {
                const found = titles.find(t => t.id === String(params.id));
                return HttpResponse.json(wrap(found));
            }),
            http.get(`*${API_URLS.TAGS}*`, () => HttpResponse.json(wrapPage([]))),
            http.get(`*${API_URLS.AUTHORS}*`, () => HttpResponse.json(wrapPage([]))),
            http.get(`*${API_URLS.PUBLISHERS}*`, () => HttpResponse.json(wrapPage([]))),
            http.get(`*${API_URLS.STORES}*`, () => HttpResponse.json(wrapPage([]))),
            http.get(`*${API_URLS.LABELS}*`, () => HttpResponse.json(wrap([]))),
            http.delete(`*${API_URLS.ADMIN_TITLES}/:id`, ({ params }) => {
                const id = String(params.id);
                titles = titles.filter(t => t.id !== id);
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardTitles />);

        expect(await screen.findByText('Berserk')).toBeInTheDocument();

        // Abre modal de criação e fecha
        await user.click(screen.getByRole('button', { name: /^novo$/i }));
        expect(screen.getByRole('dialog')).toBeInTheDocument();
        await user.click(screen.getByRole('button', { name: /cancelar/i }));

        // Exclui obra via ConfirmDeleteWithIdModal
        const deleteButtons = screen.getAllByRole('button', { name: /excluir/i });
        await user.click(deleteButtons[0]);
        await user.type(screen.getByPlaceholderText('title-99'), 'title-99');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(screen.queryByText('Berserk')).not.toBeInTheDocument();
        });
    });
});
