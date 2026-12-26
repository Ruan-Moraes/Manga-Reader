import { describe, it, expect } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardFinancial from '../DashboardFinancial';

const wrap = <T,>(data: T) => ({ success: true, data });
const wrapPage = <T,>(content: T[]) =>
    wrap({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1, last: true });

describe('DashboardFinancial — resumo financeiro, atualização de status e marcação como FAILED', () => {
    it('renderiza resumo e pagamentos, abre modal de status e marca pagamento como FAILED por ID', async () => {
        const user = userEvent.setup();
        let payment = {
            id: 'pay-101',
            userId: 'user-1',
            amount: 100.5,
            currency: 'BRL',
            status: 'PENDING',
            paymentMethod: 'PIX',
            description: 'Assinatura Mensal',
            referenceType: 'SUBSCRIPTION',
            referenceId: 'sub-1',
            createdAt: '2026-12-01T10:00:00Z',
        };

        server.use(
            http.get(`*${API_URLS.ADMIN_PAYMENTS_SUMMARY}`, () =>
                HttpResponse.json(
                    wrap({
                        totalPayments: 1,
                        totalRevenue: 250,
                        pendingRevenue: 100.5,
                        countsByStatus: { PENDING: 1, COMPLETED: 0, FAILED: 0, REFUNDED: 0 },
                        amountsByStatus: { PENDING: 100.5, COMPLETED: 0, FAILED: 0, REFUNDED: 0 },
                    }),
                ),
            ),
            http.get(`*${API_URLS.ADMIN_PAYMENTS_REVENUE_SERIES}`, () =>
                HttpResponse.json(
                    wrap({
                        entries: [{ yearMonth: '2026-12', revenue: 250, count: 1, growthPercent: 10 }],
                        totalRevenue: 250,
                        totalTransactions: 1,
                    }),
                ),
            ),
            http.get(`*${API_URLS.ADMIN_PAYMENTS}`, () => HttpResponse.json(wrapPage([payment]))),
            http.patch(`*${API_URLS.ADMIN_PAYMENTS}/:id/status`, async ({ request }) => {
                const body = (await request.json()) as { status: string };
                payment = { ...payment, status: body.status };
                return HttpResponse.json(wrap(payment));
            }),
        );

        renderWithProviders(<DashboardFinancial />);

        expect(await screen.findByText('PIX')).toBeInTheDocument();

        // Abre modal de edição de status
        await user.click(screen.getByRole('button', { name: /atualizar status do pagamento/i }));
        expect(screen.getByRole('dialog')).toBeInTheDocument();
        await user.click(screen.getByRole('button', { name: /cancelar/i }));

        // Marca pagamento como FAILED via ConfirmDeleteWithIdModal
        await user.click(screen.getByRole('button', { name: /marcar pagamento como falhou/i }));
        await user.type(screen.getByPlaceholderText('pay-101'), 'pay-101');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(payment.status).toBe('FAILED');
        });
    });
});
