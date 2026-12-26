import { describe, it, expect } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { TestProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardGroupDetail from '../DashboardGroupDetail';

describe('DashboardGroupDetail — detalhe, edição via modal e gestão de membros', () => {
    it('carrega grupo e permite editar metadados via GroupFormModal', async () => {
        const user = userEvent.setup();
        let group = {
            id: 'grp-77',
            name: 'Scan Eclipse',
            nameI18n: { 'pt-BR': 'Scan Eclipse' },
            username: 'scan-eclipse',
            description: 'Traduções semanais',
            descriptionI18n: { 'pt-BR': 'Traduções semanais' },
            status: 'active',
            rating: 4.8,
            popularity: 'HIGH',
            foundedYear: 2020,
            totalTitles: 12,
            membersCount: 1,
            members: [
                {
                    userId: 'm-1',
                    userName: 'Griffith',
                    userEmail: 'griffith@toonlira.test',
                    role: 'LIDER',
                    type: 'MEMBER',
                    joinedAt: '2026-01-01T00:00:00Z',
                },
            ],
        };

        server.use(
            http.get(`*${API_URLS.ADMIN_GROUPS}/grp-77`, () => HttpResponse.json({ success: true, data: group })),
            http.patch(`*${API_URLS.ADMIN_GROUPS}/grp-77`, async ({ request }) => {
                const body = (await request.json()) as { name?: Record<string, string> };
                const nextName = body.name?.['pt-BR'] ?? group.name;
                group = { ...group, name: nextName, nameI18n: { 'pt-BR': nextName } };
                return HttpResponse.json({ success: true, data: group });
            }),
        );

        render(
            <TestProviders>
                <MemoryRouter initialEntries={['/dashboard/groups/grp-77']}>
                    <Routes>
                        <Route path="/dashboard/groups/:groupId" element={<DashboardGroupDetail />} />
                    </Routes>
                </MemoryRouter>
            </TestProviders>,
        );

        expect(await screen.findByText('Scan Eclipse')).toBeInTheDocument();
        expect(screen.getByText('Griffith')).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: /editar/i }));
        const dialog = screen.getByRole('dialog');
        const nameInput = dialog.querySelector('input[type="text"], input:not([type])') as HTMLInputElement;
        await user.clear(nameInput);
        await user.type(nameInput, 'Scan Falcão');
        await user.click(screen.getByRole('button', { name: /salvar/i }));

        await waitFor(() => {
            expect(screen.getByText('Scan Falcão')).toBeInTheDocument();
        });
    });
});
