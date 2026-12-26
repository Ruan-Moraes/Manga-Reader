import { describe, it, expect } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { MemoryRouter, Route, Routes } from 'react-router-dom';

import { server } from '@/test/mocks/server';
import { renderWithProviders, TestProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';
import { clearSession, persistSession } from '@shared/service/session';

import Forum from '../Forum';
import ForumTopic from '../ForumTopic';

const sampleTopic = {
    id: 'topic-42',
    title: 'Análise do Arco de Chimera Ant',
    content: 'Um dos melhores arcos da história dos mangás.',
    author: {
        id: 'u-1',
        name: 'Gon Freecss',
        avatar: '',
        role: 'member',
        postCount: 12,
        joinedAt: '2026-01-01',
    },
    category: 'Teorias',
    tags: ['teoria'],
    createdAt: '2026-03-10T10:00:00Z',
    lastActivityAt: '2026-03-10T12:00:00Z',
    viewCount: 340,
    replyCount: 2,
    upvotes: 18,
    downvotes: 1,
    isPinned: false,
    isLocked: false,
    isSolved: false,
    replies: [],
};

describe('Forum & ForumTopic — integração com APIs reais e lazy-load de threads (DT-50)', () => {
    it('renderiza o feed do fórum a partir de GET /api/forum e filtra por busca', async () => {
        const user = userEvent.setup();
        server.use(
            http.get(`*${API_URLS.FORUM}`, () =>
                HttpResponse.json({
                    success: true,
                    data: {
                        content: [sampleTopic],
                        page: 0,
                        size: 100,
                        totalElements: 1,
                        totalPages: 1,
                        last: true,
                    },
                }),
            ),
            http.get(`*${API_URLS.EVENTS}`, () =>
                HttpResponse.json({
                    success: true,
                    data: { content: [], page: 0, size: 3, totalElements: 0, totalPages: 0, last: true },
                }),
            ),
        );

        renderWithProviders(<Forum />);

        await waitFor(() => {
            expect(screen.getAllByText('Análise do Arco de Chimera Ant').length).toBeGreaterThan(0);
        });

        const searchInput = screen.getByRole('textbox', { name: /buscar tópicos/i });
        await user.type(searchInput, 'inexistente-xyz');

        expect(screen.getByText(/ninguém começou a conversa ainda/i)).toBeInTheDocument();
    });

    it('carrega tópico real, raízes paginadas e expande respostas filhas sob demanda via GET /api/comments/{id}/replies', async () => {
        const user = userEvent.setup();
        server.use(
            http.get(`*${API_URLS.FORUM}/topic-42`, () =>
                HttpResponse.json({
                    success: true,
                    data: sampleTopic,
                }),
            ),
            http.get(`*${API_URLS.FORUM}`, () =>
                HttpResponse.json({
                    success: true,
                    data: { content: [sampleTopic], page: 0, size: 30, totalElements: 1, totalPages: 1, last: true },
                }),
            ),
            http.get(`*${API_URLS.COMMENTS}/target/FORUM_TOPIC/topic-42`, () =>
                HttpResponse.json({
                    success: true,
                    data: {
                        content: [
                            {
                                id: 'root-c1',
                                targetType: 'FORUM_TOPIC',
                                targetId: 'topic-42',
                                parentCommentId: null,
                                userId: 'u-2',
                                userName: 'Killua',
                                userPhoto: '',
                                isHighlighted: false,
                                edited: false,
                                createdAt: '2026-03-10T11:00:00Z',
                                updatedAt: '2026-03-10T11:00:00Z',
                                textContent: 'Comentário raiz sobre Meruem.',
                                imageContent: null,
                                upvotes: 9,
                                downvotes: 0,
                                replyCount: 1,
                            },
                        ],
                        page: 0,
                        size: 20,
                        totalElements: 1,
                        totalPages: 1,
                        last: true,
                    },
                }),
            ),
            http.get(`*${API_URLS.COMMENTS}/root-c1/replies`, () =>
                HttpResponse.json({
                    success: true,
                    data: {
                        content: [
                            {
                                id: 'child-c2',
                                targetType: 'FORUM_TOPIC',
                                targetId: 'topic-42',
                                parentCommentId: 'root-c1',
                                userId: 'u-3',
                                userName: 'Komugi',
                                userPhoto: '',
                                isHighlighted: false,
                                edited: false,
                                createdAt: '2026-03-10T11:30:00Z',
                                updatedAt: '2026-03-10T11:30:00Z',
                                textContent: 'Resposta carregada sob demanda (lazy-load)!',
                                imageContent: null,
                                upvotes: 4,
                                downvotes: 0,
                                replyCount: 0,
                            },
                        ],
                        page: 0,
                        size: 20,
                        totalElements: 1,
                        totalPages: 1,
                        last: true,
                    },
                }),
            ),
        );

        render(
            <TestProviders>
                <MemoryRouter initialEntries={['/forum/topic-42']}>
                    <Routes>
                        <Route path="/forum/:topicId" element={<ForumTopic />} />
                    </Routes>
                </MemoryRouter>
            </TestProviders>,
        );

        expect(await screen.findByRole('heading', { name: 'Análise do Arco de Chimera Ant' })).toBeInTheDocument();
        expect(await screen.findByText('Comentário raiz sobre Meruem.')).toBeInTheDocument();
        expect(screen.queryByText('Resposta carregada sob demanda (lazy-load)!')).not.toBeInTheDocument();

        const expandButton = screen.getByRole('button', { name: /ver 1 resposta/i });
        await user.click(expandButton);

        expect(await screen.findByText('Resposta carregada sob demanda (lazy-load)!')).toBeInTheDocument();
    });

    it('persiste seguir e salvar tópico via PUT /api/forum/{id}/follow e /bookmark', async () => {
        const user = userEvent.setup();
        persistSession({
            userId: 'u-1',
            name: 'Test User',
            email: 'test@example.com',
            role: 'MEMBER',
        });

        try {
            let following = false;
            let bookmarked = false;

            server.use(
                http.get(`*${API_URLS.FORUM}/topic-42`, () =>
                    HttpResponse.json({
                        success: true,
                        data: { ...sampleTopic, following, bookmarked },
                    }),
                ),
                http.get(`*${API_URLS.FORUM}`, () =>
                    HttpResponse.json({
                        success: true,
                        data: { content: [sampleTopic], page: 0, size: 30, totalElements: 1, totalPages: 1, last: true },
                    }),
                ),
                http.get(`*${API_URLS.COMMENTS}/target/FORUM_TOPIC/topic-42`, () =>
                    HttpResponse.json({
                        success: true,
                        data: { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0, last: true },
                    }),
                ),
                http.put(`*${API_URLS.FORUM}/topic-42/follow`, () => {
                    following = !following;
                    return HttpResponse.json({ success: true, data: { topicId: 'topic-42', following, bookmarked } });
                }),
                http.put(`*${API_URLS.FORUM}/topic-42/bookmark`, () => {
                    bookmarked = !bookmarked;
                    return HttpResponse.json({ success: true, data: { topicId: 'topic-42', following, bookmarked } });
                }),
            );

            render(
                <TestProviders>
                    <MemoryRouter initialEntries={['/forum/topic-42']}>
                        <Routes>
                            <Route path="/forum/:topicId" element={<ForumTopic />} />
                        </Routes>
                    </MemoryRouter>
                </TestProviders>,
            );

            expect(await screen.findByRole('heading', { name: 'Análise do Arco de Chimera Ant' })).toBeInTheDocument();

            const followBtn = screen.getByRole('button', { name: /seguir tópico/i });
            expect(followBtn).toHaveAttribute('aria-pressed', 'false');
            await user.click(followBtn);
            await waitFor(() => {
                expect(screen.getByRole('button', { name: /seguindo tópico/i })).toHaveAttribute('aria-pressed', 'true');
            });

            const bookmarkBtn = screen.getByRole('button', { name: /salvar tópico/i });
            expect(bookmarkBtn).toHaveAttribute('aria-pressed', 'false');
            await user.click(bookmarkBtn);
            await waitFor(() => {
                expect(screen.getByRole('button', { name: /salvo/i })).toHaveAttribute('aria-pressed', 'true');
            });
        } finally {
            clearSession();
        }
    });
});
