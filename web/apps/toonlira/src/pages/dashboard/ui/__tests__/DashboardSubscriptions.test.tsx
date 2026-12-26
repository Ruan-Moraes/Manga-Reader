import { describe, it, expect } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardSubscriptions from '../DashboardSubscriptions';

const wrap = <T,>(data: T) => ({ success: true, data });
const wrapPage = <T,>(content: T[]) =>
    wrap({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1, last: true });

describe('DashboardSubscriptions — abas Assinaturas, Planos e Audit Log', () => {
    it('alterna entre as 3 abas, revoga assinatura por ID, abre modal de plano e consulta audit log', async () => {
        const user = userEvent.setup();
        let revoked = false;

        server.use(
            http.get(`*${API_URLS.ADMIN_SUBSCRIPTIONS_SUMMARY}`, () =>
                HttpResponse.json(wrap({ totalActive: 5, totalExpired: 2, totalCancelled: 1 })),
            ),
            http.get(`*${API_URLS.ADMIN_SUBSCRIPTIONS_GROWTH_SERIES}`, () =>
                HttpResponse.json(
                    wrap({
                        entries: [{ yearMonth: '2026-12', newSubscriptions: 5, cancelledSubscriptions: 1, netGrowth: 4 }],
                        totalNew: 5,
                        totalCancelled: 1,
                    }),
                ),
            ),
            http.get(`*${API_URLS.ADMIN_SUBSCRIPTIONS}`, () =>
                HttpResponse.json(
                    wrapPage([
                        {
                            id: 'sub-55',
                            userId: 'user-55',
                            planPeriod: 'MONTHLY',
                            planPriceInCents: 1990,
                            startDate: '2026-12-01T00:00:00Z',
                            endDate: '2027-01-01T00:00:00Z',
                            status: revoked ? 'CANCELLED' : 'ACTIVE',
                            createdAt: '2026-12-01T00:00:00Z',
                        },
                    ]),
                ),
            ),
            http.post(`*${API_URLS.ADMIN_SUBSCRIPTIONS}/sub-55/revoke`, () => {
                revoked = true;
                return HttpResponse.json(
                    wrap({
                        id: 'sub-55',
                        userId: 'user-55',
                        planPeriod: 'MONTHLY',
                        planPriceInCents: 1990,
                        startDate: '2026-12-01T00:00:00Z',
                        endDate: '2027-01-01T00:00:00Z',
                        status: 'CANCELLED',
                        createdAt: '2026-12-01T00:00:00Z',
                    }),
                );
            }),
            http.get(`*${API_URLS.ADMIN_SUBSCRIPTION_PLANS}`, () =>
                HttpResponse.json(
                    wrapPage([
                        {
                            id: 'plan-1',
                            period: 'MONTHLY',
                            priceInCents: 1990,
                            description: 'Plano Mensal',
                            features: ['HD'],
                            active: true,
                            prices: { BRL: 1990 },
                        },
                    ]),
                ),
            ),
            http.get(`*${API_URLS.ADMIN_SUBSCRIPTIONS}/sub-55/logs`, () =>
                HttpResponse.json(
                    wrapPage([
                        {
                            id: 'log-1',
                            subscriptionId: 'sub-55',
                            userId: 'user-55',
                            action: 'GRANTED',
                            details: 'Concedido pelo admin',
                            createdAt: '2026-12-01T00:00:00Z',
                        },
                    ]),
                ),
            ),
        );

        renderWithProviders(<DashboardSubscriptions />);

        expect(await screen.findByText(/sub-55/i)).toBeInTheDocument();

        // Revoga assinatura via ConfirmDeleteWithIdModal
        await user.click(screen.getByRole('button', { name: /excluir|revogar/i }));
        await user.type(screen.getByPlaceholderText('sub-55'), 'sub-55');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(revoked).toBe(true);
        });

        // Troca para aba Planos e verifica listagem + botão novo plano
        await user.click(screen.getByRole('tab', { name: /planos/i }));
        expect(await screen.findByText('Plano Mensal')).toBeInTheDocument();
        await user.click(screen.getByRole('button', { name: /novo plano/i }));
        expect(screen.getByRole('dialog')).toBeInTheDocument();
        await user.click(screen.getByRole('button', { name: /cancelar/i }));

        // Troca para aba Logs de Auditoria
        await user.click(screen.getByRole('tab', { name: /auditoria|logs/i }));
        const logInput = screen.getByRole('textbox');
        await user.type(logInput, 'sub-55');
        expect(await screen.findByText('Concedido pelo admin')).toBeInTheDocument();
    });
});
