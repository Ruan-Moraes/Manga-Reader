import {
    cloneElement,
    isValidElement,
    useCallback,
    useEffect,
    useId,
    useLayoutEffect,
    useRef,
    useState,
    type ReactElement,
    type ReactNode,
} from 'react';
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
const VIEWPORT_MARGIN_PX = 8;

const computeCoords = (
    triggerRect: DOMRect,
    tooltipRect: { width: number; height: number },
    preferredSide: Side,
): { top: number; left: number; side: Side } => {
    const vw = typeof window !== 'undefined' ? window.innerWidth : 1024;
    const vh = typeof window !== 'undefined' ? window.innerHeight : 768;
    const tw = tooltipRect.width;
    const th = tooltipRect.height;

    let side: Side = preferredSide;
    if (side === 'top' && triggerRect.top - OFFSET_PX - th < VIEWPORT_MARGIN_PX && triggerRect.bottom + OFFSET_PX + th <= vh - VIEWPORT_MARGIN_PX) {
        side = 'bottom';
    } else if (side === 'bottom' && triggerRect.bottom + OFFSET_PX + th > vh - VIEWPORT_MARGIN_PX && triggerRect.top - OFFSET_PX - th >= VIEWPORT_MARGIN_PX) {
        side = 'top';
    } else if (side === 'left' && triggerRect.left - OFFSET_PX - tw < VIEWPORT_MARGIN_PX && triggerRect.right + OFFSET_PX + tw <= vw - VIEWPORT_MARGIN_PX) {
        side = 'right';
    } else if (side === 'right' && triggerRect.right + OFFSET_PX + tw > vw - VIEWPORT_MARGIN_PX && triggerRect.left - OFFSET_PX - tw >= VIEWPORT_MARGIN_PX) {
        side = 'left';
    }

    let top = 0;
    let left = 0;

    switch (side) {
        case 'top':
            top = triggerRect.top - OFFSET_PX - th;
            left = triggerRect.left + triggerRect.width / 2 - tw / 2;
            break;
        case 'bottom':
            top = triggerRect.bottom + OFFSET_PX;
            left = triggerRect.left + triggerRect.width / 2 - tw / 2;
            break;
        case 'left':
            top = triggerRect.top + triggerRect.height / 2 - th / 2;
            left = triggerRect.left - OFFSET_PX - tw;
            break;
        case 'right':
            top = triggerRect.top + triggerRect.height / 2 - th / 2;
            left = triggerRect.right + OFFSET_PX;
            break;
    }

    const maxLeft = Math.max(VIEWPORT_MARGIN_PX, vw - VIEWPORT_MARGIN_PX - tw);
    const maxTop = Math.max(VIEWPORT_MARGIN_PX, vh - VIEWPORT_MARGIN_PX - th);

    return {
        top: Math.min(Math.max(VIEWPORT_MARGIN_PX, top), maxTop),
        left: Math.min(Math.max(VIEWPORT_MARGIN_PX, left), maxLeft),
        side,
    };
};

/**
 * Tooltip portalizado (`FloatingPortalContext ?? document.body`) com coordenadas
 * `fixed` de viewport, flip/clamp contra bordas e associação `aria-describedby`
 * direta no elemento interativo filho (DT-58).
 */
export const Tooltip = ({ content, children, side = 'top', delay = 300 }: TooltipProps) => {
    const tooltipId = useId();
    const portalContainer = useFloatingPortalContainer();
    const triggerRef = useRef<HTMLSpanElement>(null);
    const tooltipRef = useRef<HTMLSpanElement>(null);
    const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

    const [isOpen, setIsOpen] = useState(false);
    const [coords, setCoords] = useState<{ top: number; left: number; side: Side }>({
        top: 0,
        left: 0,
        side,
    });

    const clearTimer = useCallback(() => {
        if (timerRef.current !== null) {
            clearTimeout(timerRef.current);
            timerRef.current = null;
        }
    }, []);

    const updatePosition = useCallback(() => {
        const el = triggerRef.current;
        if (!el) return;
        const tipRect = tooltipRef.current?.getBoundingClientRect() ?? { width: 0, height: 0 };
        setCoords(computeCoords(el.getBoundingClientRect(), tipRect, side));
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

    let renderedChild: ReactNode = children;
    let wrapperDescribedBy: string | undefined = isOpen ? tooltipId : undefined;

    if (isValidElement(children)) {
        const childEl = children as ReactElement<{ 'aria-describedby'?: string }>;
        const existingDescribedBy = childEl.props['aria-describedby'];
        const mergedDescribedBy = isOpen
            ? [existingDescribedBy, tooltipId].filter(Boolean).join(' ')
            : existingDescribedBy;
        renderedChild = cloneElement(childEl, { 'aria-describedby': mergedDescribedBy });
        wrapperDescribedBy = undefined;
    }

    return (
        <span
            ref={triggerRef}
            className="inline-flex"
            onMouseEnter={scheduleOpen}
            onMouseLeave={close}
            onFocus={scheduleOpen}
            onBlur={close}
            aria-describedby={wrapperDescribedBy}
        >
            {renderedChild}
            {isOpen &&
                target &&
                createPortal(
                    <span
                        ref={tooltipRef}
                        id={tooltipId}
                        role="tooltip"
                        data-side={coords.side}
                        style={{ top: `${coords.top}px`, left: `${coords.left}px` }}
                        className="pointer-events-none fixed z-ui-tooltip whitespace-nowrap rounded-ui-sm border border-ui-border bg-ui-gray-900 px-2.5 py-1 text-ui-tiny font-ui-semibold text-ui-fg-muted shadow-ui-elevated"
                    >
                        {content}
                    </span>,
                    target,
                )}
        </span>
    );
};

export default Tooltip;
