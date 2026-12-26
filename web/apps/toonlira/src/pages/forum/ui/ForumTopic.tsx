import { useMemo, useState } from 'react';
import { useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, Bookmark, ChevronDown, ChevronRight, ChevronUp, MessageSquare, User } from 'lucide-react';

import { ROUTES } from '@shared/constant/ROUTES';
import { QUERY_KEYS } from '@shared/constant/QUERY_KEYS';
import useAppNavigate from '@shared/hook/useAppNavigate';
import { requireAuth } from '@shared/service/util/requireAuth';
import {
    createComment,
    dislikeComment,
    likeComment,
    useComments,
    type CommentData,
    type CommentWithChildren,
} from '@entities/comment';
import {
    formatRelativeDate,
    getForumTopicById,
    getForumTopics,
    removeForumTopicVote,
    toggleForumTopicBookmark,
    toggleForumTopicFollow,
    voteForumTopic,
    type ForumTopic as ForumTopicData,
} from '@entities/forum';

import { Button } from '@ui/Button';
import { EmptyState } from '@ui/EmptyState';
import { Select } from '@ui/Select';
import { Skeleton } from '@ui/Skeleton';
import { SquareAvatar } from '@ui/SquareAvatar';

import { avatarColorFromId, formatViews, FORUM_TAGS, initialsFromName } from './forumData';
import { ForumComment } from './parts/ForumComment';
import { ForumPagination } from './parts/ForumPagination';
import { ForumReplyBox } from './parts/ForumReplyBox';
import { RichBody } from './parts/RichBody';
import './forum.css';

const buildNestedCommentTree = (items: CommentData[], sortMode: string): CommentWithChildren[] => {
    const map = new Map<string, CommentWithChildren>();
    for (const item of items) {
        map.set(item.id, { ...item, children: [] });
    }
    const roots: CommentWithChildren[] = [];
    for (const item of items) {
        const node = map.get(item.id)!;
        if (item.parentCommentId && map.has(item.parentCommentId)) {
            map.get(item.parentCommentId)!.children.push(node);
        } else if (!item.parentCommentId) {
            roots.push(node);
        } else {
            roots.push(node);
        }
    }

    const comparator = (a: CommentWithChildren, b: CommentWithChildren): number => {
        if (sortMode === 'best') {
            return Number(b.likeCount) - Number(b.dislikeCount) - (Number(a.likeCount) - Number(a.dislikeCount));
        }
        if (sortMode === 'oldest') {
            return new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime();
        }
        return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
    };

    const sortTree = (nodes: CommentWithChildren[]): CommentWithChildren[] =>
        [...nodes].sort(comparator).map(n => ({ ...n, children: sortTree(n.children) }));

    return sortTree(roots);
};

const ForumTopic = () => {
    const { topicId = '' } = useParams();
    const { t } = useTranslation('forum');
    const navigate = useAppNavigate();
    const queryClient = useQueryClient();

    const [replyOpen, setReplyOpen] = useState(false);
    const [replyTarget, setReplyTarget] = useState<{ id: string; name: string } | null>(null);
    const [commentSort, setCommentSort] = useState('best');
    const [commentPage, setCommentPage] = useState(1);

    const {
        data: topic,
        isLoading: isTopicLoading,
        isError: isTopicError,
    } = useQuery({
        queryKey: [QUERY_KEYS.FORUM_TOPICS, 'detail', topicId],
        queryFn: () => getForumTopicById(topicId),
        enabled: Boolean(topicId),
    });

    const { data: allTopicsPage } = useQuery({
        queryKey: [QUERY_KEYS.FORUM_TOPICS, 'related'],
        queryFn: () => getForumTopics(0, 30),
        enabled: Boolean(topic),
        staleTime: 60_000,
    });

    const {
        comments,
        totalPages: commentTotalPages,
        totalElements: totalCommentsCount,
        refetchComments,
    } = useComments(topicId, commentPage - 1, 20, {
        targetType: 'FORUM_TOPIC',
        rootsOnly: true,
    });

    const commentTree = useMemo(() => buildNestedCommentTree(comments, commentSort), [comments, commentSort]);

    const related = useMemo(() => {
        if (!topic || !allTopicsPage) return [];
        return allTopicsPage.content
            .filter(item => item.id !== topic.id && item.category === topic.category)
            .slice(0, 4);
    }, [topic, allTopicsPage]);

    const participants = useMemo(() => {
        const seen = new Map<string, { id: string; name: string }>();
        if (topic) {
            seen.set(topic.author.id || topic.author.name, {
                id: topic.author.id || topic.author.name,
                name: topic.author.name,
            });
        }
        for (const c of comments) {
            const key = c.user.id || c.user.name;
            if (!seen.has(key)) {
                seen.set(key, { id: key, name: c.user.name });
            }
        }
        return [...seen.values()];
    }, [topic, comments]);

    const invalidateTopicAndComments = async () => {
        await Promise.all([
            queryClient.invalidateQueries({ queryKey: [QUERY_KEYS.FORUM_TOPICS] }),
            refetchComments(),
        ]);
    };

    const handleTopicVote = async (direction: 'up' | 'down') => {
        if (!topic || !requireAuth(t('ui.like'))) return;
        if (topic.myVote === direction) {
            await removeForumTopicVote(topic.id);
        } else {
            await voteForumTopic(topic.id, direction);
        }
        await queryClient.invalidateQueries({ queryKey: [QUERY_KEYS.FORUM_TOPICS, 'detail', topicId] });
    };

    const handleToggleFollow = async () => {
        if (!topic || !requireAuth(t('ui.followTopic'))) return;
        const nextState = await toggleForumTopicFollow(topic.id);
        queryClient.setQueryData<ForumTopicData>([QUERY_KEYS.FORUM_TOPICS, 'detail', topicId], prev =>
            prev ? { ...prev, following: nextState.following, bookmarked: nextState.bookmarked } : prev,
        );
    };

    const handleToggleBookmark = async () => {
        if (!topic || !requireAuth(t('ui.saveTopic'))) return;
        const nextState = await toggleForumTopicBookmark(topic.id);
        queryClient.setQueryData<ForumTopicData>([QUERY_KEYS.FORUM_TOPICS, 'detail', topicId], prev =>
            prev ? { ...prev, following: nextState.following, bookmarked: nextState.bookmarked } : prev,
        );
    };

    const handleCommentVote = async (commentId: string, direction: 'up' | 'down') => {
        if (!requireAuth(t('ui.like'))) return;
        if (direction === 'up') {
            await likeComment(commentId);
        } else {
            await dislikeComment(commentId);
        }
        await refetchComments();
    };

    const handlePublishReply = async (text: string) => {
        if (!topic || !requireAuth(t('ui.reply'))) return;
        await createComment({
            targetType: 'FORUM_TOPIC',
            targetId: topic.id,
            textContent: text,
            parentCommentId: replyTarget?.id ?? null,
        });
        setReplyTarget(null);
        setReplyOpen(false);
        await invalidateTopicAndComments();
    };

    if (isTopicLoading) {
        return (
            <div className="forum-shell">
                <div className="forum-layout forum-layout-topic">
                    <main className="forum-main">
                        <Skeleton className="mb-4 h-72 w-full rounded-ui-sm" />
                        <Skeleton className="h-48 w-full rounded-ui-sm" />
                    </main>
                </div>
            </div>
        );
    }

    if (isTopicError || !topic) {
        return (
            <div className="forum-shell">
                <div className="mx-auto max-w-xl py-16">
                    <EmptyState
                        illustration="pensando"
                        title={t('topic.notFound')}
                        description={t('topic.notFoundDesc')}
                        action={
                            <Button variant="primary" onClick={() => navigate(ROUTES.FORUM)}>
                                {t('topic.backToForum')}
                            </Button>
                        }
                    />
                </div>
            </div>
        );
    }

    const author = topic.author;
    const authorLevel = Math.max(1, Math.floor((author.postCount ?? 0) / 5) + 1);
    const authorHandle = author.name.toLowerCase().replace(/\s+/g, '');

    return (
        <div className="forum-shell">
            <div className="forum-layout forum-layout-topic">
                <main className="forum-main">
                    <div className="forum-crumbs">
                        <a
                            href={ROUTES.FORUM}
                            onClick={e => {
                                e.preventDefault();
                                navigate(ROUTES.FORUM);
                            }}
                        >
                            {t('ui.breadcrumbForum')}
                        </a>
                        <ChevronRight size={11} strokeWidth={2} />
                        <span className="text-ui-fg-subtle">{t(`categories.${topic.category}`, { defaultValue: topic.category })}</span>
                        <ChevronRight size={11} strokeWidth={2} />
                        <span className="text-ui-accent">{t('ui.topicNumber', { n: topic.id.slice(0, 8) })}</span>
                    </div>

                    <article className="forum-topic">
                        <div className="forum-topic-meta">
                            {topic.isPinned && (
                                <span className="forum-topic-pin">
                                    <Bookmark size={10} strokeWidth={2} />
                                    {t('ui.pinned')}
                                </span>
                            )}
                            <span className="forum-topic-cat">{t(`categories.${topic.category}`, { defaultValue: topic.category })}</span>
                            <span className="flex-1" />
                            <span className="forum-topic-when">{formatRelativeDate(topic.createdAt)}</span>
                        </div>

                        <h1 className="forum-topic-title">{topic.title}</h1>

                        {topic.tags.length > 0 && (
                            <div className="forum-topic-tags">
                                {topic.tags.map(tg => {
                                    const tag = FORUM_TAGS[tg.toLowerCase()] ?? { label: tg, tone: 'neutral' as const };
                                    return (
                                        <span key={tg} className={`forum-tag forum-tag-${tag.tone}`}>
                                            {tag.label}
                                        </span>
                                    );
                                })}
                            </div>
                        )}

                        <div className="forum-topic-author">
                            <div className="forum-topic-author-block">
                                <div className="forum-card-avatar">
                                    <SquareAvatar
                                        initials={initialsFromName(author.name)}
                                        color={avatarColorFromId(author.id || author.name)}
                                        size={48}
                                    />
                                    {author.role === 'moderator' && <span className="forum-role-badge mod">M</span>}
                                    {author.role === 'admin' && <span className="forum-role-badge admin">A</span>}
                                </div>
                                <div>
                                    <div className="flex flex-wrap items-center gap-1.5">
                                        <span className="text-sm font-ui-extrabold tracking-wider text-ui-fg">{author.name}</span>
                                        {author.role === 'moderator' && <span className="forum-user-badge mod">{t('ui.roleMod')}</span>}
                                        {author.role === 'admin' && <span className="forum-user-badge admin">{t('ui.roleAdminShort')}</span>}
                                    </div>
                                    <div className="mt-0.5 text-[11px] text-ui-fg-subtle">
                                        {t('ui.authorMeta', {
                                            handle: authorHandle,
                                            level: authorLevel,
                                            views: topic.viewCount,
                                        })}
                                    </div>
                                </div>
                            </div>
                            <div className="forum-topic-author-actions">
                                <button
                                    type="button"
                                    className={`forum-icon-btn forum-toggle-btn ${topic.following ? 'active' : ''}`}
                                    aria-pressed={Boolean(topic.following)}
                                    aria-label={topic.following ? t('ui.followingTopic') : t('ui.followTopic')}
                                    onClick={() => void handleToggleFollow()}
                                    title={topic.following ? t('ui.followingTopic') : t('ui.followTopic')}
                                >
                                    <Bell size={16} strokeWidth={2} />
                                </button>
                                <button
                                    type="button"
                                    className={`forum-icon-btn forum-toggle-btn ${topic.bookmarked ? 'active' : ''}`}
                                    aria-pressed={Boolean(topic.bookmarked)}
                                    aria-label={topic.bookmarked ? t('ui.saved') : t('ui.saveTopic')}
                                    onClick={() => void handleToggleBookmark()}
                                    title={topic.bookmarked ? t('ui.saved') : t('ui.saveTopic')}
                                >
                                    <Bookmark size={16} strokeWidth={2} />
                                </button>
                            </div>
                        </div>

                        <div className="forum-topic-content">
                            <RichBody text={topic.content} />
                        </div>

                        <div className="forum-topic-reactions">
                            <button
                                type="button"
                                className={`forum-react forum-react-up ${topic.myVote === 'up' ? 'active' : ''}`}
                                onClick={() => void handleTopicVote('up')}
                            >
                                <ChevronUp size={14} strokeWidth={2.5} />
                                <span>{topic.upvotes}</span>
                            </button>
                            <button
                                type="button"
                                className={`forum-react forum-react-down ${topic.myVote === 'down' ? 'active' : ''}`}
                                onClick={() => void handleTopicVote('down')}
                            >
                                <ChevronDown size={14} strokeWidth={2.5} />
                                <span>{topic.downvotes}</span>
                            </button>
                            <button
                                type="button"
                                className="forum-react"
                                onClick={() => {
                                    setReplyTarget(null);
                                    setReplyOpen(true);
                                }}
                            >
                                <MessageSquare size={14} strokeWidth={2} />
                                <span>{t('ui.reply')}</span>
                            </button>
                        </div>
                    </article>

                    <div className="forum-comments-head">
                        <h2 className="forum-comments-title">
                            {t('ui.commentsCount', { count: Math.max(topic.replyCount, totalCommentsCount) })}
                        </h2>
                        <div className="forum-comments-sort">
                            <span className="ui-label text-ui-tertiary">{t('ui.sortBy')}</span>
                            <Select
                                className="w-44"
                                aria-label={t('ui.sortBy')}
                                value={commentSort}
                                onChange={e => setCommentSort(e.target.value)}
                                options={[
                                    { value: 'best', label: t('ui.sortBest') },
                                    { value: 'recent', label: t('ui.sortRecent') },
                                    { value: 'oldest', label: t('ui.sortOldest') },
                                ]}
                            />
                        </div>
                    </div>

                    <ForumReplyBox
                        open={replyOpen}
                        onToggle={() => setReplyOpen(v => !v)}
                        onSubmit={handlePublishReply}
                        replyingToName={replyTarget?.name ?? null}
                        onClearReplyTarget={() => setReplyTarget(null)}
                    />

                    <div className="forum-thread">
                        {commentTree.map(c => (
                            <ForumComment
                                key={c.id}
                                comment={c}
                                topicAuthorId={author.id}
                                onVote={(cid, dir) => void handleCommentVote(cid, dir)}
                                onReplyTo={(cid, name) => {
                                    setReplyTarget({ id: cid, name });
                                    setReplyOpen(true);
                                }}
                                onQuote={(name, quotedText) => {
                                    setReplyTarget(null);
                                    setReplyOpen(true);
                                    void quotedText;
                                    void name;
                                }}
                            />
                        ))}
                    </div>

                    <ForumPagination
                        current={commentPage}
                        totalPages={commentTotalPages}
                        onPageChange={setCommentPage}
                        className="mt-4"
                    />
                </main>

                <aside className="forum-sidebar-right">
                    {related.length > 0 && (
                        <section className="forum-panel">
                            <header className="forum-panel-head">
                                <MessageSquare size={14} strokeWidth={2} />
                                <h4>{t('ui.relatedTopics')}</h4>
                            </header>
                            <ul className="forum-recent">
                                {related.map(r => (
                                    <li key={r.id} onClick={() => navigate(ROUTES.FORUM_TOPIC(r.id))}>
                                        <div className="min-w-0 flex-1">
                                            <div className="forum-trending-title">{r.title}</div>
                                            <div className="forum-trending-meta">
                                                <MessageSquare size={10} strokeWidth={2} />
                                                {r.replyCount} · {formatViews(r.viewCount)}
                                            </div>
                                        </div>
                                    </li>
                                ))}
                            </ul>
                        </section>
                    )}

                    <section className="forum-panel">
                        <header className="forum-panel-head">
                            <User size={14} strokeWidth={2} />
                            <h4>{t('ui.participants', { count: participants.length })}</h4>
                        </header>
                        <div className="forum-participants">
                            {participants.slice(0, 8).map(u => (
                                <div key={u.id} className="forum-participant" title={u.name}>
                                    <SquareAvatar
                                        initials={initialsFromName(u.name)}
                                        color={avatarColorFromId(u.id)}
                                        size={32}
                                    />
                                </div>
                            ))}
                        </div>
                    </section>
                </aside>
            </div>
        </div>
    );
};

export default ForumTopic;
