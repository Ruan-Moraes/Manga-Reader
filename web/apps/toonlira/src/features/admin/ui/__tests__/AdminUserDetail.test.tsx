import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import type { AdminUser } from '../../model/admin.types';
import AdminUserDetail from '../AdminUserDetail';

const handleToggleVerified = vi.fn();

vi.mock('../../model/useAdminUserActions', () => ({
    default: () => ({
        isSubmitting: false,
        handleChangeRole: vi.fn(),
        handleToggleVerified,
        handleBan: vi.fn(),
        handleUnban: vi.fn(),
        handleDelete: vi.fn(),
    }),
}));

const buildUser = (verified: boolean): AdminUser => ({
    id: '00000000-0000-0000-0000-000000000001',
    name: 'Autora Toonlira',
    email: 'autora@toonlira.com',
    photoUrl: null,
    role: 'MEMBER',
    verified,
    banned: false,
    bannedAt: null,
    bannedReason: null,
    bannedUntil: null,
    createdAt: '2026-01-10T10:00:00Z',
    updatedAt: '2026-01-15T10:00:00Z',
});

describe('AdminUserDetail — selo verificado (DT-48)', () => {
    beforeEach(() => {
        handleToggleVerified.mockReset();
    });

    it('permite conceder selo verificado para usuário não verificado', async () => {
        const user = userEvent.setup();
        renderWithProviders(<AdminUserDetail user={buildUser(false)} />);

        const btn = screen.getByRole('button', { name: /conceder selo verificado/i });
        await user.click(btn);

        expect(handleToggleVerified).toHaveBeenCalledWith('00000000-0000-0000-0000-000000000001', true);
    });

    it('exibe badge Verificado e permite revogar quando usuário já possui selo', async () => {
        const user = userEvent.setup();
        renderWithProviders(<AdminUserDetail user={buildUser(true)} />);

        expect(screen.getByText('Verificado')).toBeInTheDocument();
        const btn = screen.getByRole('button', { name: /remover selo verificado/i });
        await user.click(btn);

        expect(handleToggleVerified).toHaveBeenCalledWith('00000000-0000-0000-0000-000000000001', false);
    });
});
