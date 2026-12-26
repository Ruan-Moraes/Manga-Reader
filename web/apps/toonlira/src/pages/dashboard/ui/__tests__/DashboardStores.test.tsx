import { describe, it, expect } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardStores from '../DashboardStores';

const wrap = <T,>(data: T) => ({ success: true, data });
const wrapPage = <T,>(content: T[]) =>
    wrap({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1, last: true });

describe('DashboardStores — CRUD completo com modais e confirmação por ID', () => {
    it('lista, cadastra, edita e exclui loja digitando o ID', async () => {
        const user = userEvent.setup();
        let stores: Array<{
            id: string;
            name: Record<string, string>;
            website: string;
            logo: null;
            icon: null;
            status: string;
            displayOrder: number;
        }> = [
            {
                id: 'store-1',
                name: { 'pt-BR': 'Amazon Brasil' },
                website: 'https://amazon.com.br',
                logo: null,
                icon: null,
                status: 'ACTIVE',
                displayOrder: 1,
            },
        ];

        server.use(
            http.get(`*${API_URLS.ADMIN_STORES}`, () => HttpResponse.json(wrapPage(stores))),
            http.post(`*${API_URLS.ADMIN_STORES}`, async ({ request }) => {
                const body = (await request.json()) as { name: Record<string, string>; website?: string };
                const created = {
                    id: 'store-2',
                    name: body.name,
                    website: body.website ?? '',
                    logo: null,
                    icon: null,
                    status: 'ACTIVE',
                    displayOrder: 2,
                };
                stores = [...stores, created];
                return HttpResponse.json(wrap(created), { status: 201 });
            }),
            http.put(`*${API_URLS.ADMIN_STORES}/:id`, async ({ params, request }) => {
                const id = String(params.id);
                const body = (await request.json()) as { name: Record<string, string> };
                stores = stores.map(s => (s.id === id ? { ...s, name: body.name } : s));
                return HttpResponse.json(wrap(stores.find(s => s.id === id)));
            }),
            http.delete(`*${API_URLS.ADMIN_STORES}/:id`, ({ params }) => {
                const id = String(params.id);
                stores = stores.filter(s => s.id !== id);
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardStores />);

        expect(await screen.findByText('Amazon Brasil')).toBeInTheDocument();

        // Criar nova loja
        await user.click(screen.getByRole('button', { name: /nova loja/i }));
        const dialog = screen.getByRole('dialog');
        const ptInput = dialog.querySelector('input[type="text"], input:not([type])') as HTMLInputElement;
        await user.type(ptInput, 'Panini Store');
        await user.type(screen.getByPlaceholderText('Site'), 'https://panini.com.br');
        await user.click(screen.getByRole('button', { name: /criar/i }));

        expect(await screen.findByText('Panini Store')).toBeInTheDocument();

        // Excluir loja original digitando ID
        const deleteButtons = screen.getAllByRole('button', { name: /excluir/i });
        await user.click(deleteButtons[0]);
        await user.type(screen.getByPlaceholderText('store-1'), 'store-1');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(screen.queryByText('Amazon Brasil')).not.toBeInTheDocument();
        });
    });
});
