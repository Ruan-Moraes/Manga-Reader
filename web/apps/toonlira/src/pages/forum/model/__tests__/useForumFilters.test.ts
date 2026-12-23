import { createElement, type ReactNode } from 'react';
import { act, renderHook } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { describe, it, expect } from 'vitest';

import { createTestQueryClient } from '@/test/helpers/renderWithProviders';
import type { ForumTopic } from '@entities/forum';

import { useForumFilters } from '../useForumFilters';

const wrapper = ({ children }: { children: ReactNode }) =>
    createElement(QueryClientProvider, { client: createTestQueryClient() }, children);

const sampleTopics: ForumTopic[] = [
    {
        id: 'topic-1',
        title: 'Teoria sobre Solo Leveling',
        content: 'Análise completa dos monarcas.',
        author: { id: 'u1', name: 'Ruan', avatar: '', role: 'member', postCount: 10, joinedAt: '2026-01-01' },
        category: 'Teorias',
        tags: ['teoria'],
        createdAt: '2026-03-01T10:00:00Z',
        lastActivityAt: '2026-03-01T11:00:00Z',
        viewCount: 120,
        replyCount: 2,
        upvotes: 15,
        downvotes: 0,
        isPinned: false,
        isLocked: false,
        isSolved: false,
    },
    {
        id: 'topic-2',
        title: 'Qual manhwa ler agora?',
        content: 'Buscando obras de fantasia.',
        author: { id: 'u2', name: 'Ana', avatar: '', role: 'member', postCount: 4, joinedAt: '2026-01-05' },
        category: 'Recomendações',
        tags: ['recomendacao'],
        createdAt: '2026-03-02T10:00:00Z',
        lastActivityAt: '2026-03-02T12:00:00Z',
        viewCount: 80,
        replyCount: 25,
        upvotes: 5,
        downvotes: 0,
        isPinned: false,
        isLocked: false,
        isSolved: false,
    },
];

describe('useForumFilters', () => {
    it('inicia em home/alta e expõe tópicos derivados', () => {
        const { result } = renderHook(() => useForumFilters(sampleTopics), { wrapper });
        expect(result.current.category).toBe('home');
        expect(result.current.tab).toBe('alta');
        expect(result.current.topics).toHaveLength(2);
    });

    it('atualiza categoria e aba', () => {
        const { result } = renderHook(() => useForumFilters(sampleTopics), { wrapper });
        act(() => result.current.setTab('recentes'));
        act(() => result.current.setCategory('Teorias'));
        expect(result.current.tab).toBe('recentes');
        expect(result.current.category).toBe('Teorias');
        expect(result.current.topics).toHaveLength(1);
        expect(result.current.topics[0].id).toBe('topic-1');
    });

    it('reordena os tópicos quando a aba muda para mais comentados', () => {
        const { result } = renderHook(() => useForumFilters(sampleTopics), { wrapper });
        act(() => result.current.setTab('comentados'));
        expect(result.current.topics[0].id).toBe('topic-2');
    });
});
