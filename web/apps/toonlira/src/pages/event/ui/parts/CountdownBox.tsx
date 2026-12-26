import { useTranslation } from 'react-i18next';

import { useCountdown } from '@shared/hook/useCountdown';

const Cell = ({ value, label }: { value: number; label: string }) => (
    <div className="min-w-[44px] text-center">
        <div className="text-[18px] font-ui-extrabold tabular-nums tracking-mr text-ui-on-overlay">
            {String(value).padStart(2, '0')}
        </div>
        <div className="mt-0.5 text-[9px] font-ui-bold uppercase tracking-[0.12em] text-ui-accent-fg">{label}</div>
    </div>
);

export const CountdownBox = ({ targetIso }: { targetIso: string }) => {
    const { t } = useTranslation('event');
    const c = useCountdown(targetIso);
    if (!c) return null;

    const sep = <div className="self-center text-ui-border">:</div>;

    return (
        <div className="inline-flex gap-1 rounded-ui-xs border border-ui-accent-25 bg-ui-overlay-control px-3 py-2.5 backdrop-blur-sm">
            <Cell value={c.d} label={t('ui.cdDays')} />
            {sep}
            <Cell value={c.h} label={t('ui.cdHours')} />
            {sep}
            <Cell value={c.m} label={t('ui.cdMin')} />
            {sep}
            <Cell value={c.s} label={t('ui.cdSec')} />
        </div>
    );
};
