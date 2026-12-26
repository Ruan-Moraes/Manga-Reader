import { useCallback, useEffect, useId, useLayoutEffect, useRef, useState, type ReactNode } from 'react';
import { createPortal } from 'react-dom';

import { useFloatingPortalContainer } from './FloatingPortalContext';

export interface TooltipProps {
    content: string;
    children: ReactNode;
    side?: 'top' | 'bottom' | 'left' | 'right';
    delay?: number;
}

type Side = NonNullable<TooltipProps['side']>;

const OFFSET_PX = 8;

const sideTransformClass: Record<Side, string> = {
    top: '-translate-x-1/2 -translate-y-full',
    bottom: '-translate-x-1/2',
    left: '-translate-x-full -translate-y-1/2',
    right: '-translate-y-1/2',
};

const computeCoords = (rect: DOMRect, side: Side): { top: number; left: number } => {
    switch (side) {
        case 'top':
            return { top: rect.top - OFFSET_PX, left: rect.left + rect.width / 2 };
        case 'bottom':
            return { top: rect.bottom + OFFSET_PX, left: rect.left + rect.width / 2 };
        case 'left':
            return { top: rect.top + rect.height / 2, left: rect.left - OFFSET_PX };
        case 'right':
            return { top: rect.top + rect.height / 2, left: rect.right + OFFSET_PX };
    }
};

/**
 * Tooltip portalizado (`FloatingPortalContext ?? document.body`) com coordenadas
 * `fixed` de viewport — nunca é cortado por ancestrais `overflow-hidden` nem preso
 * em contextos de empilhamento locais (DT-58).
 */
export const Tooltip = ({ content, children, side = 'top', delay = 300 }: TooltipProps) => {
    const tooltipId = useId();
    const portalContainer = useFloatingPortalContainer();
    const triggerRef = useRef<HTMLSpanElement>(null);
    const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

    const [isOpen, setIsOpen] = useState(false);
    const [coords, setCoords] = useState<{ top: number; left: number }>({ top: 0, left: 0 });

    const clearTimer = useCallback(() => {
        if (timerRef.current !== null) {
            clearTimeout(timerRef.current);
            timerRef.current = null;
        }
    }, []);

    const updatePosition = useCallback(() => {
        const el = triggerRef.current;
        if (!el) return;
        setCoords(computeCoords(el.getBoundingClientRect(), side));
    }, [side]);

    const scheduleOpen = useCallback(() => {
        clearTimer();
        if (delay <= 0) {
            updatePosition();
            setIsOpen(true);
            return;
        }
        timerRef.current = setTimeout(() => {
            updatePosition();
            setIsOpen(true);
        }, delay);
    }, [clearTimer, delay, updatePosition]);

    const close = useCallback(() => {
        clearTimer();
        setIsOpen(false);
    }, [clearTimer]);

    useEffect(() => clearTimer, [clearTimer]);

    useLayoutEffect(() => {
        if (!isOpen) return;
        updatePosition();

        const handleReposition = () => updatePosition();
        const handleKeyDown = (event: KeyboardEvent) => {
            if (event.key === 'Escape') {
                close();
            }
        };

        window.addEventListener('scroll', handleReposition, true);
        window.addEventListener('resize', handleReposition);
        window.addEventListener('keydown', handleKeyDown);
        return () => {
            window.removeEventListener('scroll', handleReposition, true);
            window.removeEventListener('resize', handleReposition);
            window.removeEventListener('keydown', handleKeyDown);
        };
    }, [close, isOpen, updatePosition]);

    const target = portalContainer ?? (typeof document !== 'undefined' ? document.body : null);

    return (
        <span
            ref={triggerRef}
            className="inline-flex"
            onMouseEnter={scheduleOpen}
            onMouseLeave={close}
            onFocus={scheduleOpen}
            onBlur={close}
            aria-describedby={isOpen ? tooltipId : undefined}
        >
            {children}
            {isOpen &&
                target &&
                createPortal(
                    <span
                        id={tooltipId}
                        role="tooltip"
                        style={{ top: `${coords.top}px`, left: `${coords.left}px` }}
                        className={`pointer-events-none fixed z-ui-tooltip whitespace-nowrap rounded-ui-sm border border-ui-border bg-ui-gray-900 px-2.5 py-1 text-ui-tiny font-ui-semibold text-ui-fg-muted shadow-ui-elevated ${sideTransformClass[side]}`}
                    >
                        {content}
                    </span>,
                    target,
                )}
        </span>
    );
};

export default Tooltip;
