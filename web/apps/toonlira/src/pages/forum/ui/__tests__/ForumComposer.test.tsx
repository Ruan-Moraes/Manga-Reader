import { describe, it, expect, beforeEach } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';
import { persistSession, clearSession } from '@shared/service/session';

import ForumComposer from '../ForumComposer';

describe('ForumComposer — React Hook Form + Zod + POST /api/forum (DT-50 / DT-44c)', () => {
    beforeEach(() => {
        clearSession();
    });

    it('exibe erros de validação Zod quando título e conteúdo são curtos demais', async () => {
        const user = userEvent.setup();
        renderWithProviders(<ForumComposer />);

        await user.click(screen.getByRole('button', { name: /publicar tópico/i }));

        const alerts = await screen.findAllByRole('alert');
        expect(alerts.length).toBeGreaterThanOrEqual(2);
    });

    it('envia POST /api/forum com payload validado quando autenticado', async () => {
        const user = userEvent.setup();
        persistSession({
            userId: 'u-1',
            name: 'Kurapika',
            email: 'kurapika@toonlira.com',
            role: 'USER',
        });

        let capturedBody: Record<string, unknown> | null = null;
        server.use(
            http.post(`*${API_URLS.FORUM}`, async ({ request }) => {
                capturedBody = (await request.json()) as Record<string, unknown>;
                return HttpResponse.json({
                    success: true,
                    data: {
                        id: 'topic-99',
                        title: capturedBody.title,
                        content: capturedBody.content,
                        category: capturedBody.category,
                        tags: capturedBody.tags,
                        author: { id: 'u-1', name: 'Kurapika', avatar: '', role: 'member', postCount: 1, joinedAt: '2026-01-01' },
                        createdAt: '2026-03-10T10:00:00Z',
                        lastActivityAt: '2026-03-10T10:00:00Z',
                        viewCount: 0,
                        replyCount: 0,
                        upvotes: 0,
                        downvotes: 0,
                        isPinned: false,
                        isLocked: false,
                        isSolved: false,
                        replies: [],
                    },
                });
            }),
        );

        renderWithProviders(<ForumComposer />);

        await user.type(screen.getByLabelText(/^título/i), 'Teoria sobre o Continente Negro');
        await user.type(
            screen.getByLabelText(/conteúdo/i),
            'Uma análise detalhada das cinco calamidades conhecidas até agora no mangá.',
        );

        await user.click(screen.getByRole('button', { name: /publicar tópico/i }));

        await waitFor(() => {
            expect(capturedBody).toMatchObject({
                title: 'Teoria sobre o Continente Negro',
                category: 'Geral',
            });
        });
    });
});
