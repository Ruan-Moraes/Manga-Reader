import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Menu, MessagesSquare, Plus, Search, X } from 'lucide-react';

import { ROUTES } from '@shared/constant/ROUTES';
import useAppNavigate from '@shared/hook/useAppNavigate';
import { illustrationUrl } from '@shared/lib/illustrations';

import { Button } from '@ui/Button';
import { Skeleton } from '@ui/Skeleton';

import { useForumFilters } from '../model/useForumFilters';
import { FORUM_CATEGORIES, type ForumTab } from './forumData';
import { forumIcon } from './forumIcons';
import { ForumPagination } from './parts/ForumPagination';
import { ForumPanelEvents, ForumPanelRanking, ForumPanelRecentComments, ForumPanelStats, ForumPanelTrending } from './parts/ForumPanels';
import { ForumSidebarNav } from './parts/ForumSidebarNav';
import { ForumTopicCard, type HoveredUser } from './parts/ForumTopicCard';
import { UserHoverCard } from './parts/UserHoverCard';
import './forum.css';

const TABS: Array<[ForumTab, string, string]> = [
    ['alta', 'tabHot', 'trending'],
    ['recentes', 'tabRecent', 'clock'],
    ['sem-resposta', 'tabUnanswered', 'comment'],
    ['comentados', 'tabMostCommented', 'forum'],
    ['seguindo', 'tabFollowing', 'heart'],
    ['fixados', 'tabPinned', 'bookmark'],
];

const Forum = () => {
    const { t } = useTranslation('forum');

    const navigate = useAppNavigate();

    const {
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
    } = useForumFilters();

    const [drawerOpen, setDrawerOpen] = useState(false);
    const [hovered, setHovered] = useState<HoveredUser | null>(null);

    const activeCatMeta = FORUM_CATEGORIES.find(c => c.key === category);
    const categoryLabel =
        category === 'home'
            ? t('ui.homeTitle')
            : t(`categories.${category}`, { defaultValue: activeCatMeta?.label ?? category });

    const pensando = illustrationUrl('pensando');

    const openTopic = (id: string) => navigate(ROUTES.FORUM_TOPIC(id));

    const openCompose = () => navigate(ROUTES.FORUM_NEW);

    const distinctAuthors = new Set(rawTopics.map(tp => tp.author.id || tp.author.name)).size;

    return (
        <div className="forum-shell">
            {drawerOpen && (
                <div className="forum-drawer-overlay" onClick={() => setDrawerOpen(false)}>
                    <aside className="forum-drawer" onClick={e => e.stopPropagation()}>
                        <div className="forum-drawer-head">
                            <span className="ui-label text-ui-accent">{t('ui.categories')}</span>
                            <button type="button" onClick={() => setDrawerOpen(false)} className="forum-icon-btn" aria-label={t('ui.close')}>
                                <X size={18} strokeWidth={2} />
                            </button>
                        </div>
                        <ForumSidebarNav
                            active={category}
                            counts={categoryCounts}
                            onSelect={k => {
                                setCategory(k);
                                setDrawerOpen(false);
                            }}
                        />
                    </aside>
                </div>
            )}

            <div className="forum-layout">
                <aside className="forum-sidebar-left">
                    <ForumSidebarNav active={category} counts={categoryCounts} onSelect={setCategory} />
                </aside>

                <main className="forum-main">
                    <div className="forum-header">
                        <div className="forum-header-top">
                            <div>
                                <div className="ui-label inline-flex items-center gap-1.5 text-ui-accent">
                                    <MessagesSquare size={13} strokeWidth={2} />
                                    {t('ui.communityForum')}
                                </div>
                                <h1 className="forum-title">{categoryLabel}</h1>
                                <p className="forum-subtitle">
                                    {t('ui.subtitle', { count: filteredTopics.length, online: distinctAuthors })}
                                </p>
                            </div>
                            <div className="forum-header-actions">
                                <button
                                    type="button"
                                    className="forum-icon-btn forum-drawer-toggle"
                                    onClick={() => setDrawerOpen(true)}
                                    aria-label={t('ui.openCategories')}
                                >
                                    <Menu size={18} strokeWidth={2} />
                                </button>
                                <Button variant="primary" icon={Plus} onClick={openCompose}>
                                    {t('ui.createTopic')}
                                </Button>
                            </div>
                        </div>

                        <div className="forum-search">
                            <Search size={16} strokeWidth={2} />
                            <input
                                value={search}
                                onChange={e => setSearch(e.target.value)}
                                placeholder={t('ui.searchPlaceholder')}
                                aria-label={t('ui.searchPlaceholder')}
                            />
                            <kbd className="forum-kbd">⌘ K</kbd>
                        </div>

                        <div className="forum-tabs">
                            {TABS.map(([key, label, icon]) => {
                                const Icon = forumIcon[icon];
                                return (
                                    <button key={key} type="button" onClick={() => setTab(key)} className={`forum-tab ${tab === key ? 'active' : ''}`}>
                                        <Icon size={14} strokeWidth={2} />
                                        {t(`ui.${label}`)}
                                    </button>
                                );
                            })}
                        </div>
                    </div>

                    {isLoading ? (
                        <div className="flex flex-col gap-3">
                            {Array.from({ length: 4 }).map((_, idx) => (
                                <Skeleton key={idx} className="h-36 w-full rounded-ui-sm" />
                            ))}
                        </div>
                    ) : topics.length === 0 ? (
                        <div className="forum-empty">
                            {pensando && <img src={pensando} width={120} height={120} alt="" />}
                            <h3 className="mt-2.5 mb-1 tracking-wider text-ui-fg">{t('ui.emptyTitle')}</h3>
                            <p className="mb-3.5 text-ui-small text-ui-fg-subtle">{t('ui.emptySub')}</p>
                            <Button variant="primary" icon={Plus} onClick={openCompose}>
                                {t('ui.createTopic')}
                            </Button>
                        </div>
                    ) : (
                        <div className="forum-feed">
                            {topics.map(tp => (
                                <ForumTopicCard
                                    key={tp.id}
                                    topic={tp}
                                    onOpen={() => openTopic(tp.id)}
                                    onUserHover={setHovered}
                                    onUserLeave={() => setHovered(null)}
                                />
                            ))}
                        </div>
                    )}

                    <ForumPagination current={page} totalPages={totalPages} onPageChange={setPage} />
                </main>

                <aside className="forum-sidebar-right">
                    <ForumPanelTrending topics={rawTopics} onOpenTopic={openTopic} />
                    <ForumPanelRecentComments topics={rawTopics} onOpenTopic={openTopic} />
                    <ForumPanelRanking topics={rawTopics} />
                    <ForumPanelEvents onNavEvents={() => navigate(ROUTES.EVENTS)} />
                    <ForumPanelStats topics={rawTopics} />
                </aside>
            </div>

            {hovered && <UserHoverCard hovered={hovered} />}
        </div>
    );
};

export default Forum;
