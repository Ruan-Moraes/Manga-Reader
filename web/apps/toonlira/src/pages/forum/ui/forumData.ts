import type { ForumTopic } from '@entities/forum';

/**
 * Metadados visuais estáticos (categorias canônicas, tons de tags e formatadores)
 * para a UI editorial do Fórum. Todos os tópicos, comentários e votos vêm das
 * APIs reais (`@entities/forum` e `@entities/comment`) — sem mocks estáticos (DT-50).
 */

export type TagTone = 'accent' | 'danger' | 'info' | 'neutral' | 'pink' | 'violet' | 'cyan' | 'green';
export type ForumTab = 'alta' | 'recentes' | 'sem-resposta' | 'comentados' | 'seguindo' | 'fixados';

export interface ForumCategoryMeta {
    key: string;
    label: string;
    icon: string;
}

export interface ForumTagMeta {
    label: string;
    tone: TagTone;
}

export const FORUM_CATEGORIES: ForumCategoryMeta[] = [
    { key: 'home', label: 'Home do fórum', icon: 'home' },
    { key: 'Geral', label: 'Geral', icon: 'forum' },
    { key: 'Recomendações', label: 'Recomendações', icon: 'heart' },
    { key: 'Spoilers', label: 'Spoilers', icon: 'eye' },
    { key: 'Teorias', label: 'Teorias', icon: 'sparkle' },
    { key: 'Notícias', label: 'Notícias', icon: 'news' },
    { key: 'Fanart', label: 'Fanart', icon: 'library' },
    { key: 'Suporte', label: 'Suporte', icon: 'bell' },
    { key: 'Off-topic', label: 'Off-topic', icon: 'comment' },
];

export const FORUM_TAGS: Record<string, ForumTagMeta> = {
    spoiler: { label: 'Spoiler', tone: 'danger' },
    teoria: { label: 'Teoria', tone: 'accent' },
    ajuda: { label: 'Ajuda', tone: 'info' },
    discussao: { label: 'Discussão', tone: 'neutral' },
    vazamento: { label: 'Vazamento', tone: 'danger' },
    anime: { label: 'Anime', tone: 'pink' },
    capitulo: { label: 'Capítulo', tone: 'accent' },
    novel: { label: 'Novel', tone: 'violet' },
    evento: { label: 'Evento', tone: 'cyan' },
    recomendacao: { label: 'Recomendação', tone: 'green' },
};

const AVATAR_PALETTE = [
    'var(--ui-accent)',
    'var(--ui-info)',
    'var(--ui-success)',
    'var(--ui-warning)',
    'var(--ui-danger)',
];

export const formatViews = (n: number): string => {
    if (n >= 1000) return `${(n / 1000).toFixed(1)}k`;
    return String(n);
};

export const initialsFromName = (name: string): string => {
    const trimmed = (name || '?').trim();
    const parts = trimmed.split(/\s+/).filter(Boolean);
    if (parts.length === 0) return '?';
    if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
    return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
};

export const avatarColorFromId = (seed: string): string => {
    let hash = 0;
    for (let i = 0; i < seed.length; i++) {
        hash = (hash * 31 + seed.charCodeAt(i)) | 0;
    }
    return AVATAR_PALETTE[Math.abs(hash) % AVATAR_PALETTE.length];
};

export const filterAndSortApiTopics = (
    source: ForumTopic[],
    category: string,
    tab: ForumTab,
    searchQuery = '',
): ForumTopic[] => {
    const q = searchQuery.trim().toLowerCase();

    const filtered = source.filter(topic => {
        if (category !== 'home' && topic.category.toLowerCase() !== category.toLowerCase()) {
            return false;
        }
        if (tab === 'sem-resposta' && topic.replyCount > 0) {
            return false;
        }
        if (tab === 'fixados' && !topic.isPinned) {
            return false;
        }
        if (q) {
            const haystack = `${topic.title} ${topic.content} ${topic.tags.join(' ')} ${topic.author.name}`.toLowerCase();
            if (!haystack.includes(q)) return false;
        }
        return true;
    });

    return [...filtered].sort((a, b) => {
        if (a.isPinned !== b.isPinned) return a.isPinned ? -1 : 1;
        switch (tab) {
            case 'alta':
                return b.upvotes + b.replyCount - (a.upvotes + a.replyCount);
            case 'comentados':
                return b.replyCount - a.replyCount;
            case 'recentes':
            case 'seguindo':
            case 'sem-resposta':
            case 'fixados':
            default:
                return new Date(b.lastActivityAt || b.createdAt).getTime() - new Date(a.lastActivityAt || a.createdAt).getTime();
        }
    });
};
