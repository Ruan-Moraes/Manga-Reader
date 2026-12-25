import { useTranslation } from 'react-i18next';

import { fmtRange, type CommunityEventView } from '../eventsData';
import { StatusPill } from './StatusPill';

export const EventNormalCard = ({ event, onOpen }: { event: CommunityEventView; onOpen: (id: string) => void }) => {
    const { t } = useTranslation('event');
    const isEnded = event.liveStatus === 'ended';

    return (
        <button
            type="button"
            onClick={() => onOpen(event.id)}
            className={`ui-focus-ring flex w-full cursor-pointer gap-3.5 rounded-ui-sm border border-ui-border bg-ui-surface-muted p-3.5 text-left transition-all duration-ui-default hover:-translate-y-0.5 hover:border-ui-border-subtle ${
                isEnded ? 'opacity-65' : ''
            }`}
        >
            <div
                className={`relative size-[72px] shrink-0 overflow-hidden rounded-ui-xs bg-gradient-to-br from-ui-accent-25 to-ui-surface-elevated ${
                    isEnded ? 'grayscale' : ''
                }`}
            >
                {event.imageUrl && (
                    <img src={event.imageUrl} alt={event.name} className="size-full object-cover" loading="lazy" />
                )}
            </div>
            <div className="flex min-w-0 flex-1 flex-col justify-between">
                <div>
                    <div className="mb-1 flex flex-wrap items-center gap-2">
                        <StatusPill status={event.liveStatus} />
                        {event.categoryLabel && (
                            <span className="text-[11px] font-ui-bold uppercase tracking-wider text-ui-fg-subtle">
                                {event.categoryLabel}
                            </span>
                        )}
                    </div>
                    <h4 className="mb-1 truncate text-ui-small font-ui-bold leading-snug tracking-mr text-ui-fg">
                        {event.name}
                    </h4>
                    <p className="line-clamp-2 text-ui-tiny leading-relaxed text-ui-fg-subtle">{event.description}</p>
                </div>
                <div className="mt-2 flex flex-wrap items-center gap-2.5 text-[11px] text-ui-fg-subtle">
                    <span>▸ {fmtRange(event.start, event.end)}</span>
                    {event.locationLabel && <span>· {event.locationLabel}</span>}
                    {event.participants > 0 && (
                        <span>· {t('ui.participantsCount', { count: event.participants })}</span>
                    )}
                </div>
            </div>
        </button>
    );
};
