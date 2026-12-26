import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';

import { AuthGuard, RoleGuard } from '../RouteGuards';
import type { UserRole } from '@entities/user';

const mockUseAuthContext = vi.fn();

vi.mock('../../model/AuthProvider', () => ({
    useAuthContext: () => mockUseAuthContext(),
}));

const renderWithRouter = (initialPath: string, element: React.ReactNode) =>
    render(
        <MemoryRouter initialEntries={[initialPath]}>
            <Routes>
                <Route path="/login" element={<div>Login Page</div>} />
                <Route path="/" element={<div>Home Page</div>} />
                <Route path="/dashboard/*" element={element} />
            </Routes>
        </MemoryRouter>,
    );

describe('RouteGuards — AuthGuard & RoleGuard', () => {
    beforeEach(() => {
        mockUseAuthContext.mockReset();
        localStorage.clear();
    });

    it('AuthGuard não renderiza nada enquanto inicializa e redireciona anônimo para /login', () => {
        mockUseAuthContext.mockReturnValue({ isLoggedIn: false, isInitializing: true, user: null });
        const { rerender } = render(
            <MemoryRouter initialEntries={['/dashboard']}>
                <Routes>
                    <Route path="/login" element={<div>Login Page</div>} />
                    <Route path="/dashboard" element={<AuthGuard><div>Área Protegida</div></AuthGuard>} />
                </Routes>
            </MemoryRouter>,
        );
        expect(screen.queryByText('Área Protegida')).not.toBeInTheDocument();
        expect(screen.queryByText('Login Page')).not.toBeInTheDocument();

        mockUseAuthContext.mockReturnValue({ isLoggedIn: false, isInitializing: false, user: null });
        rerender(
            <MemoryRouter initialEntries={['/dashboard']}>
                <Routes>
                    <Route path="/login" element={<div>Login Page</div>} />
                    <Route path="/dashboard" element={<AuthGuard><div>Área Protegida</div></AuthGuard>} />
                </Routes>
            </MemoryRouter>,
        );
        expect(screen.getByText('Login Page')).toBeInTheDocument();
    });

    it('RoleGuard bloqueia usuário comum (user) e redireciona para /', () => {
        mockUseAuthContext.mockReturnValue({
            isLoggedIn: true,
            isInitializing: false,
            user: { id: 'u-1', name: 'Leitor', role: 'user' as UserRole },
        });

        renderWithRouter(
            '/dashboard/users',
            <RoleGuard allowedRoles={['admin']}>
                <div>Painel Admin</div>
            </RoleGuard>,
        );

        expect(screen.getByText('Home Page')).toBeInTheDocument();
        expect(screen.queryByText('Painel Admin')).not.toBeInTheDocument();
    });

    it('RoleGuard permite poster em /dashboard/news mas bloqueia em rotas admin-only', () => {
        mockUseAuthContext.mockReturnValue({
            isLoggedIn: true,
            isInitializing: false,
            user: { id: 'u-2', name: 'Moderador', role: 'poster' as UserRole },
        });

        const { unmount } = renderWithRouter(
            '/dashboard/news',
            <RoleGuard allowedRoles={['admin', 'poster']}>
                <div>Gestão de Notícias</div>
            </RoleGuard>,
        );
        expect(screen.getByText('Gestão de Notícias')).toBeInTheDocument();
        unmount();

        renderWithRouter(
            '/dashboard/users',
            <RoleGuard allowedRoles={['admin']}>
                <div>Gestão de Usuários</div>
            </RoleGuard>,
        );
        expect(screen.getByText('Home Page')).toBeInTheDocument();
    });

    it('RoleGuard libera admin em rotas admin-only', () => {
        mockUseAuthContext.mockReturnValue({
            isLoggedIn: true,
            isInitializing: false,
            user: { id: 'u-3', name: 'Admin', role: 'admin' as UserRole },
        });

        renderWithRouter(
            '/dashboard/users',
            <RoleGuard allowedRoles={['admin']}>
                <div>Gestão de Usuários</div>
            </RoleGuard>,
        );

        expect(screen.getByText('Gestão de Usuários')).toBeInTheDocument();
    });
});
