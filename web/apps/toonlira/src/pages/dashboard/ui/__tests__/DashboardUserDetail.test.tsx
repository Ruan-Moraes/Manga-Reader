import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { TestProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardUserDetail from '../DashboardUserDetail';

describe('DashboardUserDetail — carregamento, erro+retry e detalhes do usuário', () => {
    it('exibe erro com retry e carrega perfil administrativo do usuário', async () => {
        const user = userEvent.setup();
        let shouldFail = true;

        server.use(
            http.get(`*${API_URLS.ADMIN_USERS}/u-42`, () => {
                if (shouldFail) {
                    return HttpResponse.json({ success: false }, { status: 500 });
                }
                return HttpResponse.json({
                    success: true,
                    data: {
                        id: 'u-42',
                        name: 'Guts Admin Detail',
                        email: 'guts@toonlira.test',
                        role: 'MEMBER',
                        banned: false,
                        verified: false,
                        createdAt: '2026-01-01T00:00:00Z',
                    },
                });
            }),
        );

        render(
            <TestProviders>
                <MemoryRouter initialEntries={['/dashboard/users/u-42']}>
                    <Routes>
                        <Route path="/dashboard/users/:userId" element={<DashboardUserDetail />} />
                    </Routes>
                </MemoryRouter>
            </TestProviders>,
        );

        const retryBtn = await screen.findByRole('button', { name: /tentar novamente/i });
        shouldFail = false;
        await user.click(retryBtn);

        expect((await screen.findAllByText('Guts Admin Detail')).length).toBeGreaterThan(0);
        expect(screen.getByText('guts@toonlira.test')).toBeInTheDocument();
    });
});
