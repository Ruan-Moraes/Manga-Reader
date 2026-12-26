import { useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { Calendar, MessageSquare, Newspaper, Sparkles, TrendingUp } from 'lucide-react';

import { QUERY_KEYS } from '@shared/constant/QUERY_KEYS';
import { formatEventDate, getEvents } from '@entities/event';
import { formatRelativeDate, type ForumTopic } from '@entities/forum';
import { SquareAvatar } from '@ui/SquareAvatar';

import { avatarColorFromId, initialsFromName } from '../forumData';

interface PanelTopicsProps {
    topics: ForumTopic[];
    onOpenTopic: (id: string) => void;
}

export const ForumPanelTrending = ({ topics, onOpenTopic }: PanelTopicsProps) => {
    const { t } = useTranslation('forum');
    const trending = useMemo(
        () =>
            [...topics]
                .sort((a, b) => b.upvotes + b.replyCount - (a.upvotes + a.replyCount))
                .slice(0, 5),
        [topics],
    );

    if (trending.length === 0) return null;

    return (
        <section className="forum-panel">
            <header className="forum-panel-head">
                <TrendingUp size={14} strokeWidth={2} />
                <h4>{t('ui.panelTrending')}</h4>
            </header>
            <ol className="forum-trending">
                {trending.map((tp, i) => (
                    <li key={tp.id} onClick={() => onOpenTopic(tp.id)}>
                        <span className="forum-trending-rank">{i + 1}</span>
                        <div className="min-w-0 flex-1">
                            <div className="forum-trending-title">{tp.title}</div>
                            <div className="forum-trending-meta">
                                <MessageSquare size={10} strokeWidth={2} />
                                {t('ui.repliesShort', { count: tp.replyCount })}
                                <span className="font-ui-extrabold text-ui-accent">· +{tp.upvotes}</span>
                            </div>
                        </div>
                    </li>
                ))}
            </ol>
        </section>
    );
};

export const ForumPanelRecentComments = ({ topics, onOpenTopic }: PanelTopicsProps) => {
    const { t } = useTranslation('forum');
    const recentActive = useMemo(
        () =>
            [...topics]
                .filter(tp => tp.replyCount > 0)
                .sort((a, b) => new Date(b.lastActivityAt || b.createdAt).getTime() - new Date(a.lastActivityAt || a.createdAt).getTime())
                .slice(0, 4),
        [topics],
    );

    if (recentActive.length === 0) return null;

    return (
        <section className="forum-panel">
            <header className="forum-panel-head">
                <MessageSquare size={14} strokeWidth={2} />
                <h4>{t('ui.panelRecent')}</h4>
            </header>
            <ul className="forum-recent">
                {recentActive.map(tp => (
                    <li key={tp.id} onClick={() => onOpenTopic(tp.id)}>
                        <SquareAvatar
                            initials={initialsFromName(tp.author.name)}
                            color={avatarColorFromId(tp.author.id || tp.author.name)}
                            size={30}
                        />
                        <div className="min-w-0 flex-1">
                            <div className="forum-recent-head">
                                <span className="text-xs font-ui-bold tracking-wider text-ui-fg">{tp.author.name}</span>
                                <span className="text-[11px] text-ui-tertiary">
                                    · {formatRelativeDate(tp.lastActivityAt || tp.createdAt)}
                                </span>
                            </div>
                            <div className="forum-recent-text">{tp.title}</div>
                            <div className="forum-recent-on">
                                {t('ui.repliesShort', { count: tp.replyCount })}
                            </div>
                        </div>
                    </li>
                ))}
            </ul>
        </section>
    );
};

export const ForumPanelRanking = ({ topics }: { topics: ForumTopic[] }) => {
    const { t } = useTranslation('forum');
    const ranking = useMemo(() => {
        const byAuthor = new Map<string, { id: string; name: string; posts: number; points: number }>();
        for (const tp of topics) {
            const key = tp.author.id || tp.author.name;
            const prev = byAuthor.get(key);
            const topicPoints = tp.upvotes * 5 + tp.replyCount * 2 + 10;
            if (prev) {
                prev.posts += 1;
                prev.points += topicPoints;
            } else {
                byAuthor.set(key, {
                    id: key,
                    name: tp.author.name,
                    posts: Math.max(1, tp.author.postCount || 1),
                    points: topicPoints,
                });
            }
        }
        return [...byAuthor.values()].sort((a, b) => b.points - a.points).slice(0, 5);
    }, [topics]);

    if (ranking.length === 0) return null;

    return (
        <section className="forum-panel">
            <header className="forum-panel-head">
                <Sparkles size={14} strokeWidth={2} />
                <h4>{t('ui.panelRanking')}</h4>
            </header>
            <ol className="forum-ranking">
                {ranking.map((r, i) => {
                    const podium = i === 0 ? 'gold' : i === 1 ? 'silver' : i === 2 ? 'bronze' : '';
                    const level = Math.max(1, Math.floor(r.posts / 5) + 1);
                    return (
                        <li key={r.id}>
                            <span className={`forum-rank-pos ${podium}`}>{i + 1}</span>
                            <SquareAvatar initials={initialsFromName(r.name)} color={avatarColorFromId(r.id)} size={28} />
                            <div className="min-w-0 flex-1">
                                <div className="forum-rank-name">{r.name}</div>
                                <div className="forum-rank-meta">{t('ui.rankMeta', { level, posts: r.posts })}</div>
                            </div>
                            <div className="forum-rank-points">{r.points}</div>
                        </li>
                    );
                })}
            </ol>
        </section>
    );
};

export const ForumPanelEvents = ({ onNavEvents }: { onNavEvents: () => void }) => {
    const { t } = useTranslation('forum');
    const { data } = useQuery({
        queryKey: [QUERY_KEYS.EVENTS, 'forum-panel'],
        queryFn: () => getEvents(0, 3),
        staleTime: 60_000,
    });
    const events = data?.content ?? [];

    return (
        <section className="forum-panel">
            <header className="forum-panel-head">
                <Calendar size={14} strokeWidth={2} />
                <h4>{t('ui.panelEvents')}</h4>
            </header>
            {events.length > 0 && (
                <ul className="forum-events">
                    {events.map(e => (
                        <li key={e.id}>
                            <div className="forum-event-when">{formatEventDate(e.startDate)}</div>
                            <div className="forum-event-title">{e.title}</div>
                            <span className="forum-event-badge">{e.type}</span>
                        </li>
                    ))}
                </ul>
            )}
            <button type="button" className="forum-panel-link" onClick={onNavEvents}>
                {t('ui.seeAllEvents')}
            </button>
        </section>
    );
};

export const ForumPanelStats = ({ topics }: { topics: ForumTopic[] }) => {
    const { t } = useTranslation('forum');
    const stats = useMemo(() => {
        const totalReplies = topics.reduce((sum, tp) => sum + tp.replyCount, 0);
        const distinctAuthors = new Set(topics.map(tp => tp.author.id || tp.author.name)).size;
        return {
            topicsCount: topics.length,
            repliesCount: totalReplies,
            authorsCount: distinctAuthors,
        };
    }, [topics]);

    return (
        <section className="forum-panel forum-panel-stats">
            <header className="forum-panel-head">
                <Newspaper size={14} strokeWidth={2} />
                <h4>{t('ui.panelStats')}</h4>
            </header>
            <div className="forum-stats-grid">
                <div className="forum-stat-tile">
                    <div className="forum-stat-tile-v">{stats.authorsCount}</div>
                    <div className="forum-stat-tile-l">
                        <span className="forum-online-dot" />
                        {t('stats.activeMembers')}
                    </div>
                </div>
                <div className="forum-stat-tile">
                    <div className="forum-stat-tile-v">{stats.topicsCount}</div>
                    <div className="forum-stat-tile-l">{t('stats.topics')}</div>
                </div>
                <div className="forum-stat-tile">
                    <div className="forum-stat-tile-v">{stats.repliesCount}</div>
                    <div className="forum-stat-tile-l">{t('stats.replies')}</div>
                </div>
                <div className="forum-stat-tile">
                    <div className="forum-stat-tile-v">
                        {topics.reduce((sum, tp) => sum + tp.viewCount, 0)}
                    </div>
                    <div className="forum-stat-tile-l">{t('stats.views')}</div>
                </div>
            </div>
        </section>
    );
};
