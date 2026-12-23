import { useCallback, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ArrowRight, ChevronDown, ChevronUp, MessageSquare, MessagesSquare } from 'lucide-react';

import { getCommentReplies, type CommentWithChildren } from '@entities/comment';
import { formatRelativeDate } from '@entities/forum';
import { SquareAvatar } from '@ui/SquareAvatar';

import { avatarColorFromId, initialsFromName } from '../forumData';
import { RichBody } from './RichBody';

const MAX_NESTED_DEPTH = 4;

interface ForumCommentProps {
    comment: CommentWithChildren;
    topicAuthorId?: string;
    depth?: number;
    onVote: (commentId: string, direction: 'up' | 'down') => void;
    onReplyTo: (commentId: string, authorName: string) => void;
    onQuote: (authorName: string, text: string) => void;
}

export const ForumComment = ({
    comment,
    topicAuthorId,
    depth = 0,
    onVote,
    onReplyTo,
    onQuote,
}: ForumCommentProps) => {
    const { t } = useTranslation('forum');
    const { t: tComment } = useTranslation('comment');

    const [lazyChildren, setLazyChildren] = useState<CommentWithChildren[]>([]);
    const [nextPage, setNextPage] = useState(0);
    const [hasMore, setHasMore] = useState(false);
    const [isLoadingReplies, setIsLoadingReplies] = useState(false);
    const [expandedDeep, setExpandedDeep] = useState(false);

    const children = useMemo(() => {
        if (lazyChildren.length === 0) return comment.children;
        const seen = new Set(comment.children.map(c => c.id));
        return [...comment.children, ...lazyChildren.filter(c => !seen.has(c.id))];
    }, [comment.children, lazyChildren]);

    const expectedReplies = Math.max(children.length, comment.replyCount ?? 0);
    const hasUnloadedReplies = children.length < expectedReplies && nextPage === 0;
    const reachedDepthCap = depth >= MAX_NESTED_DEPTH;

    const loadRepliesPage = useCallback(
        async (pageToLoad: number) => {
            setIsLoadingReplies(true);
            try {
                const res = await getCommentReplies(comment.id, pageToLoad, 20);
                const mapped: CommentWithChildren[] = res.content.map(item => ({
                    ...item,
                    children: [],
                }));
                setLazyChildren(prev => {
                    const existing = new Set(prev.map(p => p.id));
                    return [...prev, ...mapped.filter(m => !existing.has(m.id))];
                });
                setNextPage(pageToLoad + 1);
                setHasMore(!res.last && res.page + 1 < res.totalPages);
            } finally {
                setIsLoadingReplies(false);
            }
        },
        [comment.id],
    );

    const handleExpandDeep = () => {
        setExpandedDeep(true);
        if (hasUnloadedReplies && !isLoadingReplies) {
            void loadRepliesPage(0);
        }
    };

    const userName = comment.user.name || 'Leitor';
    const isOP = Boolean(topicAuthorId && comment.user.id === topicAuthorId);
    const isMod = Boolean(comment.user.moderator?.isModerator);
    const role = isMod ? 'mod' : null;
    const bodyText = comment.textContent ?? '';

    return (
        <article className={`forum-comment ${role ?? ''} ${depth > 0 ? 'nested' : ''}`}>
            <div className="forum-card-avatar">
                <SquareAvatar
                    initials={initialsFromName(userName)}
                    color={avatarColorFromId(comment.user.id || userName)}
                    size={depth > 0 ? 32 : 38}
                />
                {role === 'mod' && <span className="forum-role-badge mod">M</span>}
            </div>
            <div className="forum-comment-body">
                <div className="forum-comment-head">
                    <span className="forum-comment-name">{userName}</span>
                    {isOP && <span className="forum-user-badge op">{t('ui.op')}</span>}
                    {role === 'mod' && <span className="forum-user-badge mod">{t('ui.roleMod')}</span>}
                    <span className="forum-comment-when">· {formatRelativeDate(comment.createdAt)}</span>
                    {comment.edited && <span className="forum-comment-edited">· {t('ui.edited')}</span>}
                </div>

                <div className="forum-comment-text">
                    <RichBody text={bodyText} />
                </div>

                <div className="forum-comment-actions">
                    <button
                        type="button"
                        className="forum-react-mini forum-react-up"
                        onClick={() => onVote(comment.id, 'up')}
                        aria-label={tComment('actions.like')}
                    >
                        <ChevronUp size={13} strokeWidth={2.5} />
                        <span>{comment.likeCount}</span>
                    </button>
                    <button
                        type="button"
                        className="forum-react-mini"
                        onClick={() => onVote(comment.id, 'down')}
                        aria-label={tComment('actions.dislike')}
                    >
                        <ChevronDown size={13} strokeWidth={2.5} />
                        <span>{comment.dislikeCount}</span>
                    </button>
                    <button
                        type="button"
                        className="forum-react-mini"
                        onClick={() => onReplyTo(comment.id, userName)}
                    >
                        <MessageSquare size={12} strokeWidth={2} />
                        <span>{t('ui.reply')}</span>
                    </button>
                    <button
                        type="button"
                        className="forum-react-mini"
                        onClick={() => onQuote(userName, bodyText)}
                    >
                        <span className="text-sm leading-none font-ui-extrabold">&quot;</span>
                        <span>{t('ui.quote')}</span>
                    </button>
                </div>

                {expectedReplies > 0 && (
                    <div className="forum-comment-replies">
                        {reachedDepthCap && !expandedDeep ? (
                            <button
                                type="button"
                                className="mt-2 inline-flex items-center gap-1.5 rounded-ui-xs border border-ui-border bg-ui-surface px-2.5 py-1 text-ui-tiny font-ui-bold text-ui-accent-fg transition-colors hover:border-ui-accent-50"
                                onClick={handleExpandDeep}
                            >
                                <MessagesSquare size={12} />
                                <span>{tComment('thread.continue', { count: expectedReplies })}</span>
                                <ArrowRight size={12} />
                            </button>
                        ) : (
                            <>
                                {children.map(r => (
                                    <ForumComment
                                        key={r.id}
                                        comment={r}
                                        topicAuthorId={topicAuthorId}
                                        depth={reachedDepthCap ? depth : depth + 1}
                                        onVote={onVote}
                                        onReplyTo={onReplyTo}
                                        onQuote={onQuote}
                                    />
                                ))}
                                {isLoadingReplies && (
                                    <div className="py-1 text-ui-tiny text-ui-fg-subtle">{tComment('thread.loading')}</div>
                                )}
                                {(hasMore || (hasUnloadedReplies && !reachedDepthCap)) && !isLoadingReplies && (
                                    <button
                                        type="button"
                                        className="mt-2 inline-flex items-center gap-1.5 rounded-ui-xs border border-ui-border bg-ui-surface px-2.5 py-1 text-ui-tiny font-ui-bold text-ui-accent-fg transition-colors hover:border-ui-accent-50"
                                        onClick={() => void loadRepliesPage(nextPage)}
                                    >
                                        <span>
                                            {nextPage === 0
                                                ? tComment('thread.show', { count: expectedReplies - children.length })
                                                : tComment('thread.loadMore')}
                                        </span>
                                    </button>
                                )}
                            </>
                        )}
                    </div>
                )}
            </div>
        </article>
    );
};
