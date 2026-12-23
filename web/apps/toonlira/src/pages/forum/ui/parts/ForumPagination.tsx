import { ChevronLeft, ChevronRight } from 'lucide-react';
import { useTranslation } from 'react-i18next';

interface ForumPaginationProps {
    current: number;
    totalPages: number;
    onPageChange: (page: number) => void;
    className?: string;
}

export const ForumPagination = ({ current, totalPages, onPageChange, className = '' }: ForumPaginationProps) => {
    const { t } = useTranslation('forum');

    if (totalPages <= 1) {
        return null;
    }

    const visiblePages: number[] = [];
    const maxButtons = Math.min(totalPages, 5);
    const start = Math.max(1, Math.min(current - 2, totalPages - maxButtons + 1));
    for (let i = 0; i < maxButtons; i++) {
        visiblePages.push(start + i);
    }

    return (
        <div className={`forum-pagination ${className}`.trim()}>
            <button
                type="button"
                disabled={current <= 1}
                onClick={() => onPageChange(current - 1)}
                className="forum-page-btn"
                aria-label={t('ui.prevPage')}
            >
                <ChevronLeft size={14} strokeWidth={2} />
            </button>
            {visiblePages.map(p => (
                <button
                    key={p}
                    type="button"
                    onClick={() => onPageChange(p)}
                    className={`forum-page-btn ${p === current ? 'active' : ''}`}
                >
                    {p}
                </button>
            ))}
            {visiblePages[visiblePages.length - 1] < totalPages && (
                <>
                    <span className="px-2 text-ui-tertiary">…</span>
                    <button type="button" onClick={() => onPageChange(totalPages)} className="forum-page-btn">
                        {totalPages}
                    </button>
                </>
            )}
            <button
                type="button"
                disabled={current >= totalPages}
                onClick={() => onPageChange(current + 1)}
                className="forum-page-btn"
                aria-label={t('ui.nextPage')}
            >
                <ChevronRight size={14} strokeWidth={2} />
            </button>
        </div>
    );
};
