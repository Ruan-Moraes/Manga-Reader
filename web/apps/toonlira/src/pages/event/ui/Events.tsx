import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';

import { ROUTES } from '@shared/constant/ROUTES';
import { QUERY_KEYS } from '@shared/constant/QUERY_KEYS';
import useAppNavigate from '@shared/hook/useAppNavigate';
import { getEvents } from '@entities/event';
import { Skeleton } from '@ui/Skeleton';

import { toCommunityEventView } from './eventsData';
import { EventNormalCard } from './parts/EventNormalCard';
import { EventSpecialCard } from './parts/EventSpecialCard';
import './events.css';

type Filter = 'all' | 'special' | 'normal' | 'active' | 'ended';

const SectionHeader = ({ glyph, label, count }: { glyph: string; label: string; count: number }) => (
    <div className="mb-3.5 flex items-baseline gap-2.5 border-b border-ui-separator pb-2.5">
        <span className="text-ui-small text-ui-accent-fg">{glyph}</span>
        <h2 className="m-0 text-ui-body font-ui-extrabold uppercase tracking-[0.08em] text-ui-fg">{label}</h2>
        <span className="ml-auto text-ui-tiny text-ui-fg-disabled">{count}</span>
    </div>
);

const Events = () => {
    const { t } = useTranslation('event');
    const navigate = useAppNavigate();

    const [filter, setFilter] = useState<Filter>('all');
    const [query, setQuery] = useState('');

    const { data, isLoading } = useQuery({
        queryKey: [QUERY_KEYS.EVENTS, 'page-feed'],
        queryFn: () => getEvents(0, 60),
    });

    const mappedEvents = useMemo(
        () => (data?.content ?? []).map(toCommunityEventView),
        [data?.content],
    );

    const filtered = useMemo(() => {
        const q = query.trim().toLowerCase();
        return mappedEvents.filter(ev => {
            if (filter === 'special' && ev.type !== 'special') return false;
            if (filter === 'normal' && ev.type !== 'normal') return false;
            if (filter === 'active' && ev.liveStatus !== 'active') return false;
            if (filter === 'ended' && ev.liveStatus !== 'ended') return false;
            if (q) {
                const haystack = `${ev.name} ${ev.locationLabel ?? ''} ${ev.categoryLabel}`.toLowerCase();
                if (!haystack.includes(q)) return false;
            }
            return true;
        });
    }, [filter, mappedEvents, query]);

    const specials = filtered.filter(e => e.type === 'special');
    const normals = filtered.filter(e => e.type === 'normal');

    const open = (id: string) => navigate(ROUTES.EVENT_DETAIL(id));

    const filters: Array<[Filter, string]> = [
        ['all', t('ui.filterAll')],
        ['special', t('ui.filterSpecial')],
        ['normal', t('ui.filterNormal')],
        ['active', t('ui.filterActive')],
        ['ended', t('ui.filterEnded')],
    ];

    return (
        <main className="events-page w-full">
            <div className="mb-6">
                <div className="mb-1.5 text-[11px] font-ui-extrabold uppercase tracking-[0.12em] text-ui-accent-fg">
                    {t('page.eyebrow')}
                </div>
                <h1 className="mb-2 text-[clamp(24px,5vw,32px)] font-ui-extrabold tracking-mr text-ui-fg">
                    {t('page.title')}
                </h1>
                <p className="max-w-[540px] text-ui-body leading-relaxed text-ui-fg-subtle">{t('ui.sub')}</p>
            </div>

            <div className="mb-7 flex flex-col gap-3">
                <div className="relative">
                    <span className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-ui-small text-ui-fg-disabled">
                        ⌕
                    </span>
                    <input
                        type="text"
                        value={query}
                        onChange={e => setQuery(e.target.value)}
                        placeholder={t('ui.searchPlaceholder')}
                        aria-label={t('ui.searchPlaceholder')}
                        className="w-full rounded-ui-xs border border-ui-border bg-ui-surface-muted py-3 pl-9 pr-4 text-ui-body tracking-mr text-ui-fg outline-none transition-colors focus:border-ui-accent-border"
                    />
                </div>
                <div className="-mx-3 flex gap-2 overflow-x-auto px-3 pb-1">
                    {filters.map(([id, label]) => {
                        const active = filter === id;
                        return (
                            <button
                                key={id}
                                type="button"
                                onClick={() => setFilter(id)}
                                className={`ui-focus-ring shrink-0 cursor-pointer rounded-ui-xs border px-4 py-2 text-ui-tiny font-ui-bold uppercase tracking-[0.08em] transition-colors ${
                                    active
                                        ? 'border-ui-accent-border bg-ui-accent text-ui-on-accent'
                                        : 'border-ui-surface-elevated bg-transparent text-ui-fg-muted hover:border-ui-border'
                                }`}
                            >
                                {label}
                            </button>
                        );
                    })}
                </div>
            </div>

            {isLoading ? (
                <div className="grid gap-4 sm:grid-cols-2">
                    <Skeleton className="h-56 w-full rounded-ui-md" />
                    <Skeleton className="h-56 w-full rounded-ui-md" />
                </div>
            ) : (
                <>
                    {specials.length > 0 && (
                        <section className="mb-9">
                            <SectionHeader glyph="✦" label={t('ui.specialEvents')} count={specials.length} />
                            <div className="events-special-grid">
                                {specials.map(ev => (
                                    <EventSpecialCard key={ev.id} event={ev} onOpen={open} />
                                ))}
                            </div>
                        </section>
                    )}

                    {normals.length > 0 && (
                        <section>
                            <SectionHeader glyph="●" label={t('ui.normalEvents')} count={normals.length} />
                            <div className="events-normal-grid">
                                {normals.map(ev => (
                                    <EventNormalCard key={ev.id} event={ev} onOpen={open} />
                                ))}
                            </div>
                        </section>
                    )}

                    {filtered.length === 0 && (
                        <div className="px-5 py-16 text-center text-ui-fg-disabled">
                            <div className="mb-2 text-4xl">⚐</div>
                            <div className="text-ui-body text-ui-fg-subtle">{t('ui.empty')}</div>
                        </div>
                    )}
                </>
            )}
        </main>
    );
};

export default Events;
