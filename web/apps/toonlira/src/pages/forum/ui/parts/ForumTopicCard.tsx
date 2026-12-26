import { useTranslation } from 'react-i18next';
import { Bookmark, ChevronUp, Eye, MessageSquare, TrendingUp } from 'lucide-react';

import { formatRelativeDate, type ForumAuthor, type ForumTopic } from '@entities/forum';
import { SquareAvatar } from '@ui/SquareAvatar';

import { avatarColorFromId, formatViews, FORUM_TAGS, initialsFromName } from '../forumData';

export interface HoveredUser {
    author: ForumAuthor;
    at: DOMRect;
}

interface ForumTopicCardProps {
    topic: ForumTopic;
    onOpen: () => void;
    onUserHover: (u: HoveredUser) => void;
    onUserLeave: () => void;
}

export const ForumTopicCard = ({ topic, onOpen, onUserHover, onUserLeave }: ForumTopicCardProps) => {
    const { t } = useTranslation('forum');
    const author = topic.author;
    const isHot = topic.upvotes >= 10 || topic.replyCount >= 10;
    const authorInitials = initialsFromName(author.name);
    const authorColor = avatarColorFromId(author.id || author.name);
    const excerpt = topic.content.length > 180 ? `${topic.content.slice(0, 180)}…` : topic.content;

    return (
        <article className="forum-card" onClick={onOpen}>
            {topic.isPinned && (
                <div className="forum-card-pin">
                    <Bookmark size={10} strokeWidth={2} />
                    {t('ui.pinned')}
                </div>
            )}
            {isHot && !topic.isPinned && (
                <div className="forum-card-hot">
                    <TrendingUp size={10} strokeWidth={2} />
                    {t('ui.hot')}
                </div>
            )}

            <div className="forum-card-main">
                <div
                    className="forum-card-avatar"
                    onMouseEnter={e => onUserHover({ author, at: e.currentTarget.getBoundingClientRect() })}
                    onMouseLeave={onUserLeave}
                    onClick={e => e.stopPropagation()}
                >
                    <SquareAvatar initials={authorInitials} color={authorColor} size={44} />
                    {author.role === 'moderator' && <span className="forum-role-badge mod">M</span>}
                    {author.role === 'admin' && <span className="forum-role-badge admin">A</span>}
                </div>

                <div className="forum-card-body">
                    <div className="forum-card-meta">
                        <span className="forum-author" onClick={e => e.stopPropagation()}>
                            {author.name}
                        </span>
                        <span className="forum-meta-dot">·</span>
                        <span>{formatRelativeDate(topic.createdAt)}</span>
                        <span className="forum-meta-dot">·</span>
                        <span className="forum-card-cat">{t(`categories.${topic.category}`, { defaultValue: topic.category })}</span>
                    </div>

                    <h3 className="forum-card-title">{topic.title}</h3>
                    <p className="forum-card-excerpt">{excerpt}</p>

                    {topic.tags.length > 0 && (
                        <div className="forum-card-tags">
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

                    <div className="forum-card-footer">
                        <div className="forum-card-stats">
                            <span className="forum-stat">
                                <MessageSquare size={13} strokeWidth={2} />
                                {topic.replyCount}
                            </span>
                            <span className="forum-stat">
                                <Eye size={13} strokeWidth={2} />
                                {formatViews(topic.viewCount)}
                            </span>
                            <span className="forum-stat forum-stat-up">
                                <ChevronUp size={13} strokeWidth={2.5} />
                                {topic.upvotes}
                            </span>
                        </div>
                        <div className="forum-last-reply" onClick={e => e.stopPropagation()}>
                            <span className="ui-label text-ui-tertiary">{t('ui.lastReply')}</span>
                            <div className="forum-last-reply-line">
                                <SquareAvatar initials={authorInitials} color={authorColor} size={22} />
                                <span className="text-xs font-ui-bold tracking-wider text-ui-fg">{author.name}</span>
                                <span className="text-[11px] text-ui-fg-subtle">
                                    · {formatRelativeDate(topic.lastActivityAt || topic.createdAt)}
                                </span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </article>
    );
};
