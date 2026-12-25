import { useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';

import { ROUTES } from '@shared/constant/ROUTES';
import useAppNavigate from '@shared/hook/useAppNavigate';
import { useEventDetails } from '@entities/event';
import { Button } from '@ui/Button';
import { Skeleton } from '@ui/Skeleton';

import { fmtRange, toCommunityEventView, type EventLiveStatus } from './eventsData';
import { CountdownBox } from './parts/CountdownBox';
import { EventNormalCard } from './parts/EventNormalCard';
import { StatusPill } from './parts/StatusPill';
import './events.css';

const Stat = ({ label, value, highlight = false }: { label: string; value: string | number; highlight?: boolean }) => (
    <div className="rounded-ui-xs border border-ui-border bg-ui-surface-muted px-3.5 py-3">
        <div className="mb-1 text-[10px] font-ui-bold uppercase tracking-[0.12em] text-ui-fg-subtle">{label}</div>
        <div className={`text-ui-body font-ui-bold tracking-mr ${highlight ? 'text-ui-accent-fg' : 'text-ui-fg'}`}>
            {value}
        </div>
    </div>
);

const EventDetails = () => {
    const { eventId } = useParams();
    const { t } = useTranslation('event');
    const navigate = useAppNavigate();
    const back = () => navigate(ROUTES.EVENTS);

    const { event: rawEvent, relatedEvents: rawRelated, isLoading, isError } = useEventDetails(eventId ?? '');

    if (isLoading) {
        return (
            <main className="events-page space-y-4 py-8">
                <Skeleton className="h-56 w-full rounded-ui-md" />
                <Skeleton className="h-10 w-2/3" />
                <Skeleton className="h-24 w-full" />
            </main>
        );
    }

    if (isError || !rawEvent) {
        return (
            <div className="events-page px-5 py-20 text-center">
                <div className="mb-4 text-ui-body text-ui-fg-subtle">{t('notFound')}</div>
                <Button variant="primary" onClick={back}>
                    {t('backToEventsShort')}
                </Button>
            </div>
        );
    }

    const event = toCommunityEventView(rawEvent);
    const related = rawRelated.map(toCommunityEventView);
    const status = event.liveStatus;
    const isSpecial = event.type === 'special';

    const statusLabel: Record<EventLiveStatus, string> = {
        active: t('ui.statusActive'),
        upcoming: t('ui.statusUpcoming'),
        ended: t('ui.statusEnded'),
    };

    return (
        <main>
            <div className="relative h-[min(280px,40vw)] min-h-[200px] overflow-hidden bg-gradient-to-br from-ui-accent-50 via-ui-surface-elevated to-ui-primary">
                {event.imageUrl && (
                    <img src={event.imageUrl} alt={event.name} className="size-full object-cover" />
                )}
                <div aria-hidden className="absolute inset-0 bg-gradient-to-b from-black/20 to-ui-primary" />
                <button
                    type="button"
                    onClick={back}
                    aria-label={t('backToEventsShort')}
                    className="ui-focus-ring absolute left-4 top-4 z-ui-base flex size-10 cursor-pointer items-center justify-center rounded-ui-xs border border-ui-border-subtle bg-ui-overlay text-lg text-ui-on-overlay backdrop-blur-sm"
                >
                    ‹
                </button>
            </div>

            <div className="events-page relative z-ui-base -mt-14">
                <div className="mb-3 flex flex-wrap items-center gap-2">
                    {isSpecial && (
                        <span className="inline-flex items-center gap-1.5 rounded-ui-xs border border-ui-accent-border bg-ui-overlay-strong px-3 py-1.5 text-[11px] font-ui-extrabold uppercase tracking-[0.12em] text-ui-accent-fg">
                            <span className="size-1.5 rounded-ui-full bg-ui-accent" />
                            {t('ui.special')}
                        </span>
                    )}
                    <StatusPill status={status} />
                    {event.categoryLabel && (
                        <span className="rounded-ui-xs border border-ui-border bg-ui-surface-muted px-2.5 py-1 text-[11px] font-ui-bold uppercase tracking-wider text-ui-fg-subtle">
                            {event.categoryLabel}
                        </span>
                    )}
                </div>

                {event.tagline && (
                    <div className="mb-2 text-ui-tiny font-ui-bold uppercase tracking-[0.1em] text-ui-accent-fg">
                        {event.tagline}
                    </div>
                )}
                <h1 className="mb-3 text-[clamp(24px,5vw,36px)] font-ui-extrabold leading-tight tracking-mr text-ui-fg">
                    {event.name}
                </h1>
                <p className="mb-6 max-w-[680px] text-ui-body leading-relaxed tracking-mr text-ui-fg-muted">
                    {event.description}
                </p>

                <div className="mb-6 grid grid-cols-2 gap-3 sm:grid-cols-4">
                    <Stat label={t('ui.statPeriod')} value={fmtRange(event.start, event.end)} />
                    {event.locationLabel && <Stat label={t('details.location')} value={event.locationLabel} />}
                    {event.participants > 0 && (
                        <Stat label={t('ui.statParticipants')} value={event.participants.toLocaleString('pt-BR')} />
                    )}
                    <Stat label={t('ui.statStatus')} value={statusLabel[status]} highlight={status === 'active'} />
                </div>

                {(status === 'active' || status === 'upcoming') && (
                    <div className="mb-6">
                        <div className="mb-2 text-[11px] font-ui-bold uppercase tracking-[0.12em] text-ui-fg-disabled">
                            {status === 'active' ? t('ui.endsIn') : t('ui.startsIn')}
                        </div>
                        <CountdownBox targetIso={status === 'active' ? event.end : event.start} />
                    </div>
                )}

                {event.schedule.length > 0 && (
                    <div className="mb-6">
                        <h3 className="mb-3 text-ui-small font-ui-extrabold uppercase tracking-[0.08em] text-ui-fg">
                            {t('details.schedule')}
                        </h3>
                        <div className="flex flex-col gap-2">
                            {event.schedule.map((item, index) => (
                                <div
                                    key={`${index}-${item}`}
                                    className="flex items-center gap-2.5 rounded-ui-xs border border-ui-border bg-ui-surface-muted px-3.5 py-2.5"
                                >
                                    <span className="text-ui-small text-ui-accent-fg">◆</span>
                                    <span className="text-ui-small tracking-mr text-ui-fg-muted">{item}</span>
                                </div>
                            ))}
                        </div>
                    </div>
                )}

                <Button
                    type="button"
                    variant="primary"
                    disabled={status === 'ended'}
                    className="w-full max-w-[320px] uppercase tracking-[0.12em]"
                >
                    {status === 'active'
                        ? t('ui.ctaActive')
                        : status === 'upcoming'
                          ? t('ui.ctaUpcoming')
                          : t('ui.ctaEnded')}
                </Button>

                {related.length > 0 && (
                    <section className="mt-12 border-t border-ui-separator pt-8" aria-label={t('details.related')}>
                        <h2 className="mb-4 text-ui-body font-ui-extrabold uppercase tracking-[0.08em] text-ui-fg">
                            {t('details.related')}
                        </h2>
                        <div className="events-normal-grid">
                            {related.map(rel => (
                                <EventNormalCard
                                    key={rel.id}
                                    event={rel}
                                    onOpen={id => navigate(ROUTES.EVENT_DETAIL(id))}
                                />
                            ))}
                        </div>
                    </section>
                )}
            </div>
        </main>
    );
};

export default EventDetails;
