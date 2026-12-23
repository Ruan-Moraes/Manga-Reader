import { describe, it, expect } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import CommentReplies from '../parts/CommentReplies';

describe('CommentReplies — lazy-loading paginado de subárvore (DT-50)', () => {
    it('carrega respostas sob demanda via GET /api/comments/{id}/replies quando replies inicia vazio mas replyCount > 0', async () => {
        const user = userEvent.setup();
        server.use(
            http.get(`*${API_URLS.COMMENTS}/parent-99/replies`, () =>
                HttpResponse.json({
                    success: true,
                    data: {
                        content: [
                            {
                                id: 'lazy-1',
                                targetType: 'TITLE',
                                targetId: 't-1',
                                parentCommentId: 'parent-99',
                                userId: 'u-10',
                                userName: 'Kurapika',
                                userPhoto: '',
                                isHighlighted: false,
                                edited: false,
                                createdAt: '2026-03-10T10:00:00Z',
                                updatedAt: '2026-03-10T10:00:00Z',
                                textContent: 'Resposta lazy-loaded em CommentReplies',
                                imageContent: null,
                                upvotes: 3,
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

        renderWithProviders(
            <CommentReplies
                parentCommentId="parent-99"
                replies={[]}
                replyCount={1}
                parentName="Leorio"
                reachedMaxDepth={false}
                renderReply={reply => <div>{reply.textContent}</div>}
                renderLeaf={leaf => <div>{leaf.textContent}</div>}
            />,
        );

        const toggleBtn = screen.getByRole('button', { name: /ver 1 resposta/i });
        await user.click(toggleBtn);

        expect(await screen.findByText('Resposta lazy-loaded em CommentReplies')).toBeInTheDocument();
    });
});
