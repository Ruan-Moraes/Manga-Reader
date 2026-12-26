import { describe, it, expect } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import DashboardUsers from '../DashboardUsers';
import DashboardNews from '../DashboardNews';
import DashboardEvents from '../DashboardEvents';
import DashboardGroups from '../DashboardGroups';
import DashboardTags from '../DashboardTags';

const wrap = <T,>(data: T) => ({ success: true, data });
const wrapPage = <T,>(content: T[]) =>
    wrap({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1, last: true });

describe('Fluxos CRUD reais (MSW) — Users, News, Events, Groups e Tags', () => {
    it('DashboardUsers: lista usuários, abre modal de detalhes e exclui usuário digitando o ID', async () => {
        const user = userEvent.setup();
        let users = [
            {
                id: 'usr-10',
                name: 'Casca Membro',
                email: 'casca@toonlira.test',
                role: 'MEMBER',
                banned: false,
                verified: false,
                createdAt: '2026-01-01T00:00:00Z',
            },
        ];

        server.use(
            http.get(`*${API_URLS.ADMIN_USERS}`, () => HttpResponse.json(wrapPage(users))),
            http.delete(`*${API_URLS.ADMIN_USERS}/:id`, ({ params }) => {
                users = users.filter(u => u.id !== String(params.id));
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardUsers />);

        const userMatches = await screen.findAllByText('Casca Membro');
        expect(userMatches.length).toBeGreaterThan(0);

        // Abre modal de detalhes clicando na linha
        await user.click(userMatches[0]);
        expect(screen.getByRole('dialog')).toBeInTheDocument();
        await user.click(screen.getAllByRole('button', { name: /fechar/i }).at(-1)!);

        // Exclui usuário via ConfirmDeleteWithIdModal
        await user.click(screen.getByRole('button', { name: /excluir usuário/i }));
        await user.type(screen.getByPlaceholderText('usr-10'), 'usr-10');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(users).toHaveLength(0);
            expect(screen.getByText(/nenhum usuário encontrado/i)).toBeInTheDocument();
        });
    });

    it('DashboardNews: lista notícias, abre modal de criação e exclui notícia por ID', async () => {
        const user = userEvent.setup();
        let newsList = [
            {
                id: 'news-10',
                slug: 'lancamento-volume',
                title: { 'pt-BR': 'Lançamento do Volume 42' },
                subtitle: { 'pt-BR': 'Novo arco' },
                excerpt: { 'pt-BR': 'Resumo' },
                category: 'PRINCIPAIS',
                tags: [],
                readTime: 4,
                views: 50,
                isExclusive: false,
                isFeatured: false,
                status: 'DRAFT',
                createdAt: '2026-01-01T00:00:00Z',
                updatedAt: '2026-01-01T00:00:00Z',
            },
        ];

        server.use(
            http.get(`*${API_URLS.ADMIN_NEWS}`, () => HttpResponse.json(wrapPage(newsList))),
            http.get(`*${API_URLS.LABELS}*`, () => HttpResponse.json(wrap([{ value: 'PRINCIPAIS', label: 'Principais' }]))),
            http.delete(`*${API_URLS.ADMIN_NEWS}/:id`, ({ params }) => {
                newsList = newsList.filter(n => n.id !== String(params.id));
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardNews />);

        expect(await screen.findByText('Lançamento do Volume 42')).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: /^nova$/i }));
        expect(screen.getByRole('dialog')).toBeInTheDocument();
        await user.click(screen.getByRole('button', { name: /cancelar/i }));

        await user.click(screen.getByRole('button', { name: /excluir notícia/i }));
        await user.type(screen.getByPlaceholderText('news-10'), 'news-10');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(screen.queryByText('Lançamento do Volume 42')).not.toBeInTheDocument();
        });
    });

    it('DashboardEvents: lista eventos, abre modal de cadastro e exclui evento por ID', async () => {
        const user = userEvent.setup();
        let events = [
            {
                id: 'evt-10',
                title: { 'pt-BR': 'Anime Friends 2026' },
                subtitle: { 'pt-BR': 'São Paulo' },
                description: { 'pt-BR': 'Maior evento' },
                status: 'COMING_SOON',
                timeline: 'UPCOMING',
                type: 'CONVENCAO',
                startDate: '2026-07-10T10:00:00Z',
                endDate: '2026-07-12T20:00:00Z',
                participants: 120,
            },
        ];

        server.use(
            http.get(`*${API_URLS.ADMIN_EVENTS}`, () => HttpResponse.json(wrapPage(events))),
            http.get(`*${API_URLS.LABELS}*`, () => HttpResponse.json(wrap([]))),
            http.delete(`*${API_URLS.ADMIN_EVENTS}/:id`, ({ params }) => {
                events = events.filter(e => e.id !== String(params.id));
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardEvents />);

        expect(await screen.findByText('Anime Friends 2026')).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: /^novo$/i }));
        expect(screen.getByRole('dialog')).toBeInTheDocument();
        await user.click(screen.getByRole('button', { name: /cancelar/i }));

        await user.click(screen.getByRole('button', { name: /excluir evento/i }));
        await user.type(screen.getByPlaceholderText('evt-10'), 'evt-10');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(screen.queryByText('Anime Friends 2026')).not.toBeInTheDocument();
        });
    });

    it('DashboardGroups: lista grupos, abre modal de detalhes e exclui grupo por ID', async () => {
        const user = userEvent.setup();
        let groups = [
            {
                id: 'grp-10',
                name: { 'pt-BR': 'Scan Falcão' },
                username: 'scan-falcao',
                status: 'active',
                rating: 4.5,
                totalTitles: 8,
                membersCount: 3,
                members: [],
            },
        ];

        server.use(
            http.get(`*${API_URLS.ADMIN_GROUPS}`, () => HttpResponse.json(wrapPage(groups))),
            http.delete(`*${API_URLS.ADMIN_GROUPS}/:id`, ({ params }) => {
                groups = groups.filter(g => g.id !== String(params.id));
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardGroups />);

        expect(await screen.findByText('Scan Falcão')).toBeInTheDocument();

        await user.click(screen.getByText('Scan Falcão'));
        expect(screen.getByRole('dialog')).toBeInTheDocument();
        await user.click(screen.getAllByRole('button', { name: /fechar/i }).at(-1)!);

        await user.click(screen.getByRole('button', { name: /excluir grupo/i }));
        await user.type(screen.getByPlaceholderText('grp-10'), 'grp-10');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(screen.queryByText('Scan Falcão')).not.toBeInTheDocument();
        });
    });

    it('DashboardTags: lista, cria nova tag i18n e exclui tag digitando o ID', async () => {
        const user = userEvent.setup();
        let tags: Array<{ value: number; label: Record<string, string> }> = [
            { value: 30, label: { 'pt-BR': 'Seinen', 'en-US': 'Seinen' } },
        ];

        server.use(
            http.get(`*${API_URLS.TAGS}/admin`, () => HttpResponse.json(wrapPage(tags))),
            http.post(`*${API_URLS.TAGS}`, async ({ request }) => {
                const body = (await request.json()) as { label: Record<string, string> };
                const created = { value: 31, label: body.label };
                tags = [...tags, created];
                return HttpResponse.json(wrap({ value: 31, label: body.label['pt-BR'] }), { status: 201 });
            }),
            http.delete(`*${API_URLS.TAGS}/:id`, ({ params }) => {
                const id = Number(params.id);
                tags = tags.filter(t => t.value !== id);
                return new HttpResponse(null, { status: 204 });
            }),
        );

        renderWithProviders(<DashboardTags />);

        expect(await screen.findByText('Seinen')).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: /nova tag/i }));
        const dialog = screen.getByRole('dialog');
        const ptInput = dialog.querySelector('input[type="text"], input:not([type])') as HTMLInputElement;
        await user.type(ptInput, 'Isekai');
        await user.click(screen.getByRole('button', { name: /salvar/i }));

        expect(await screen.findByText('Isekai')).toBeInTheDocument();

        const deleteButtons = screen.getAllByRole('button', { name: /excluir tag/i });
        await user.click(deleteButtons[0]);
        await user.type(screen.getByPlaceholderText('30'), '30');
        await user.click(screen.getAllByRole('button', { name: /excluir/i }).at(-1)!);

        await waitFor(() => {
            expect(screen.queryByText('Seinen')).not.toBeInTheDocument();
        });
    });
});
