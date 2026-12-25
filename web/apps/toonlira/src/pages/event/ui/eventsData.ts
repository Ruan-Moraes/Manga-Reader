import type { EventData } from '@entities/event';

/**
 * Adaptadores puros de apresentação de `EventData` (`@entities/event`) para os
 * cards e a página de detalhes de eventos (DT-44). Nenhum dado mock estático vive aqui.
 */

export type EventKind = 'special' | 'normal';
export type EventLiveStatus = 'upcoming' | 'active' | 'ended';

export interface CommunityEventView {
    id: string;
    type: EventKind;
    categoryLabel: string;
    name: string;
    tagline?: string;
    description: string;
    imageUrl?: string;
    start: string;
    end: string;
    liveStatus: EventLiveStatus;
    locationLabel?: string;
    organizerName?: string;
    priceLabel?: string;
    schedule: string[];
    specialGuests: string[];
    participants: number;
    interested: number;
}

export const resolveEventLiveStatus = (ev: EventData, now = new Date()): EventLiveStatus => {
    if (ev.status === 'ended' || ev.timeline === 'past') return 'ended';
    if (ev.status === 'happening_now' || ev.timeline === 'ongoing') return 'active';

    const start = new Date(ev.startDate);
    const end = new Date(ev.endDate);
    if (!Number.isNaN(end.getTime()) && now > end) return 'ended';
    if (!Number.isNaN(start.getTime()) && !Number.isNaN(end.getTime()) && now >= start && now <= end) {
        return 'active';
    }
    return 'upcoming';
};

export const toCommunityEventView = (ev: EventData): CommunityEventView => {
    const locationParts = ev.location
        ? ev.location.isOnline
            ? ['Online']
            : [ev.location.label, ev.location.city].filter(Boolean)
        : [];

    return {
        id: ev.id,
        type: ev.isFeatured ? 'special' : 'normal',
        categoryLabel: ev.type || '',
        name: ev.title,
        tagline: ev.subtitle || undefined,
        description: ev.description || '',
        imageUrl: ev.image || undefined,
        start: ev.startDate,
        end: ev.endDate,
        liveStatus: resolveEventLiveStatus(ev),
        locationLabel: locationParts.join(' · ') || undefined,
        organizerName: ev.organizer?.name || undefined,
        priceLabel: ev.priceLabel || undefined,
        schedule: ev.schedule ?? [],
        specialGuests: ev.specialGuests ?? [],
        participants: ev.participants ?? 0,
        interested: ev.interested ?? 0,
    };
};

const extractDatePart = (iso: string): [string, string, string] | null => {
    if (!iso) return null;
    const datePart = iso.slice(0, 10);
    const parts = datePart.split('-');
    if (parts.length !== 3) return null;
    return [parts[0], parts[1], parts[2]];
};

export const fmtRange = (s: string, e: string): string => {
    const start = extractDatePart(s);
    const end = extractDatePart(e);
    if (!start) return s;
    const [sy, sm, sd] = start;
    if (!end || (sy === end[0] && sm === end[1] && sd === end[2])) {
        return `${sd}/${sm}/${sy.slice(2)}`;
    }
    const [, em, ed] = end;
    if (sm === em) return `${sd}–${ed}/${sm}`;
    return `${sd}/${sm} – ${ed}/${em}`;
};
