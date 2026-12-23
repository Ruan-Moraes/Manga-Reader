import { useCallback, useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';

import { QUERY_KEYS } from '@shared/constant/QUERY_KEYS';
import { getForumTopics, paginateTopics, type ForumTopic } from '@entities/forum';

import { filterAndSortApiTopics, type ForumTab } from '../ui/forumData';

/**
 * Estado e carregamento real do feed do fórum via `@entities/forum` (DT-50).
 */
export const useForumFilters = (initialTopics?: ForumTopic[]) => {
    const [category, setCategoryState] = useState('home');
    const [tab, setTabState] = useState<ForumTab>('alta');
    const [search, setSearchState] = useState('');
    const [page, setPage] = useState(1);

    const { data, isLoading, isError, refetch } = useQuery({
        queryKey: [QUERY_KEYS.FORUM_TOPICS, 'feed'],
        queryFn: () => getForumTopics(0, 100),
        enabled: initialTopics === undefined,
        staleTime: 30_000,
    });

    const rawTopics = useMemo(() => initialTopics ?? data?.content ?? [], [initialTopics, data]);

    const filteredTopics = useMemo(
        () => filterAndSortApiTopics(rawTopics, category, tab, search),
        [rawTopics, category, tab, search],
    );

    const { items: topics, totalPages } = useMemo(
        () => paginateTopics(filteredTopics, page),
        [filteredTopics, page],
    );

    const categoryCounts = useMemo(() => {
        const counts: Record<string, number> = { home: rawTopics.length };
        for (const tp of rawTopics) {
            counts[tp.category] = (counts[tp.category] ?? 0) + 1;
        }
        return counts;
    }, [rawTopics]);

    const setCategory = useCallback((next: string) => {
        setCategoryState(next);
        setPage(1);
    }, []);

    const setTab = useCallback((next: ForumTab) => {
        setTabState(next);
        setPage(1);
    }, []);

    const setSearch = useCallback((next: string) => {
        setSearchState(next);
        setPage(1);
    }, []);

    return {
        category,
        setCategory,
        tab,
        setTab,
        search,
        setSearch,
        page,
        setPage,
        totalPages,
        rawTopics,
        filteredTopics,
        topics,
        categoryCounts,
        isLoading,
        isError,
        refetch,
    };
};

export default useForumFilters;
