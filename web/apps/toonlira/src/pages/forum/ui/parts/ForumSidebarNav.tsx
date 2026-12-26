import { useTranslation } from 'react-i18next';

import { FORUM_CATEGORIES } from '../forumData';
import { forumIcon } from '../forumIcons';

interface ForumSidebarNavProps {
    active: string;
    onSelect: (key: string) => void;
    counts?: Record<string, number>;
}

const compact = (n: number) => (n >= 1000 ? `${(n / 1000).toFixed(1)}k` : String(n));

export const ForumSidebarNav = ({ active, onSelect, counts = {} }: ForumSidebarNavProps) => {
    const { t } = useTranslation('forum');

    return (
        <nav className="forum-cats">
            {FORUM_CATEGORIES.map(c => {
                const Icon = forumIcon[c.icon] ?? forumIcon.forum;
                const count = counts[c.key] ?? 0;
                const label = c.key === 'home' ? t('ui.homeTitle') : t(`categories.${c.key}`, { defaultValue: c.label });
                return (
                    <button key={c.key} type="button" onClick={() => onSelect(c.key)} className={`forum-cat ${active === c.key ? 'active' : ''}`}>
                        <span className="forum-cat-icon">
                            <Icon size={16} strokeWidth={2} />
                        </span>
                        <span className="forum-cat-label">{label}</span>
                        <span className="forum-cat-count">{compact(count)}</span>
                    </button>
                );
            })}
            <div className="forum-cats-foot">
                <div className="ui-label mb-1.5 text-ui-tertiary">{t('ui.rules')}</div>
                <p className="m-0 text-[11px] leading-relaxed text-ui-fg-subtle">
                    {t('ui.rulesBefore')} <span className="font-ui-bold text-ui-danger">[spoiler]</span> {t('ui.rulesAfter')}
                </p>
            </div>
        </nav>
    );
};
