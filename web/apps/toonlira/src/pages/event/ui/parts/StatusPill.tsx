import { useTranslation } from 'react-i18next';

import type { EventLiveStatus } from '../eventsData';

const PILL_STYLES: Record<EventLiveStatus, { key: string; wrapper: string; dot: string }> = {
    active: {
        key: 'statusActive',
        wrapper: 'bg-ui-accent-10 text-ui-accent-fg',
        dot: 'bg-ui-accent shadow-[0_0_8px_var(--ui-accent)]',
    },
    upcoming: {
        key: 'statusUpcoming',
        wrapper: 'bg-ui-surface-elevated text-ui-fg-muted',
        dot: 'bg-ui-fg-subtle',
    },
    ended: {
        key: 'statusEnded',
        wrapper: 'bg-ui-surface-elevated text-ui-fg-disabled',
        dot: 'bg-ui-fg-disabled',
    },
};

export const StatusPill = ({ status }: { status: EventLiveStatus }) => {
    const { t } = useTranslation('event');
    const cfg = PILL_STYLES[status];

    return (
        <span
            className={`inline-flex items-center gap-1.5 rounded-ui-xs px-2.5 py-1 text-[11px] font-ui-bold uppercase tracking-[0.08em] ${cfg.wrapper}`}
        >
            <span className={`size-1.5 rounded-ui-full ${cfg.dot}`} />
            {t(`ui.${cfg.key}`)}
        </span>
    );
};
