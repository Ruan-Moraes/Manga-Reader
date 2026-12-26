import { useTranslation } from 'react-i18next';

import { fmtRange, type CommunityEventView } from '../eventsData';
import { CountdownBox } from './CountdownBox';
import { StatusPill } from './StatusPill';

export const EventSpecialCard = ({ event, onOpen }: { event: CommunityEventView; onOpen: (id: string) => void }) => {
    const { t } = useTranslation('event');
    const isActive = event.liveStatus === 'active';
    const isUpcoming = event.liveStatus === 'upcoming';

    return (
        <div
            onClick={() => onOpen(event.id)}
            className="relative cursor-pointer overflow-hidden rounded-ui-md border border-ui-accent-border bg-ui-surface-muted shadow-ui-elevated transition-transform duration-ui-default hover:-translate-y-0.5"
        >
            <div className="relative h-44 overflow-hidden bg-gradient-to-br from-ui-accent-50 via-ui-surface-elevated to-ui-primary">
                {event.imageUrl && (
                    <img src={event.imageUrl} alt={event.name} className="size-full object-cover" loading="lazy" />
                )}
                <div aria-hidden className="absolute inset-0 bg-gradient-to-b from-transparent via-black/30 to-black/85" />

                <div className="absolute left-3.5 top-3.5 flex items-center gap-2">
                    <span className="inline-flex items-center gap-1.5 rounded-ui-xs border border-ui-accent-border bg-ui-overlay-strong px-3 py-1.5 text-[11px] font-ui-extrabold uppercase tracking-[0.12em] text-ui-accent-fg">
                        <span className="size-1.5 rounded-ui-full bg-ui-accent" />
                        {t('ui.special')}
                    </span>
                    <StatusPill status={event.liveStatus} />
                </div>

                <div className="absolute bottom-3.5 left-4 right-4">
                    {event.tagline && (
                        <div className="mb-1 text-[11px] font-ui-bold uppercase tracking-[0.1em] text-ui-on-overlay">
                            {event.tagline}
                        </div>
                    )}
                    <h3 className="text-[clamp(18px,3vw,24px)] font-ui-extrabold leading-tight tracking-mr text-ui-on-overlay">
                        {event.name}
                    </h3>
                </div>
            </div>

            <div className="p-4 sm:p-5">
                <p className="mb-3.5 text-ui-small leading-relaxed tracking-mr text-ui-fg-muted">{event.description}</p>

                <div className="mb-3.5 flex flex-wrap items-center gap-2.5 text-ui-tiny text-ui-fg-subtle">
                    <div className="inline-flex items-center gap-1.5">
                        <span className="text-ui-accent-fg">▸</span>
                        {fmtRange(event.start, event.end)}
                    </div>
                    {event.locationLabel && <div>· {event.locationLabel}</div>}
                    {event.participants > 0 && <div>· {t('ui.participantsCount', { count: event.participants })}</div>}
                </div>

                {(isActive || isUpcoming) && (
                    <div className="mb-3.5">
                        <div className="mb-1.5 text-[10px] font-ui-bold uppercase tracking-[0.12em] text-ui-fg-disabled">
                            {isActive ? t('ui.endsIn') : t('ui.startsIn')}
                        </div>
                        <CountdownBox targetIso={isActive ? event.end : event.start} />
                    </div>
                )}

                <button
                    type="button"
                    onClick={e => {
                        e.stopPropagation();
                        onOpen(event.id);
                    }}
                    className={`ui-focus-ring w-full cursor-pointer rounded-ui-xs border border-ui-accent-border px-4 py-3 text-ui-small font-ui-extrabold uppercase tracking-[0.1em] transition-colors ${
                        isActive ? 'bg-ui-accent text-ui-on-accent' : 'bg-transparent text-ui-fg hover:bg-ui-accent-10'
                    }`}
                >
                    {t('ui.viewDetails')}
                </button>
            </div>
        </div>
    );
};
