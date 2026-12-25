import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { MemoryRouter, Route, Routes } from 'react-router-dom';

import { server } from '@/test/mocks/server';
import { renderWithProviders, TestProviders } from '@/test/helpers/renderWithProviders';
import { API_URLS } from '@shared/constant/API_URLS';

import Events from '../Events';
import EventDetails from '../EventDetails';

const sampleEvent = {
    id: 'evt-101',
    title: 'Anime Friends 2026',
    subtitle: 'O maior festival otaku do Brasil',
    description: 'Quatro dias de painéis, mangakás convidados e lançamentos exclusivos.',
    image: 'https://cdn.toonlira.local/events/af2026.jpg',
    gallery: [],
    startDate: '2026-07-10T10:00:00',
    endDate: '2026-07-13T22:00:00',
    timezone: 'America/Sao_Paulo',
    timeline: 'upcoming',
    status: 'registrations_open',
    type: 'Convenção',
    location: {
        label: 'Distrito Anhembi',
        address: 'Av. Olavo Fontoura, 1209',
        city: 'São Paulo',
        isOnline: false,
        mapLink: '',
        directions: '',
    },
    organizer: {
        id: 'org-1',
        name: 'Maru Division',
        avatar: '',
        profileLink: '',
        contact: 'contato@af.com',
    },
    priceLabel: 'R$ 90',
    participants: 1500,
    interested: 4200,
    isFeatured: true,
    schedule: ['10h — Abertura dos portões', '15h — Painel Toonlira'],
    specialGuests: [],
    socialLinks: {},
    comments: [],
    relatedEventIds: ['evt-102'],
};

const relatedEvent = {
    ...sampleEvent,
    id: 'evt-102',
    title: 'CCXP 2026 — Artists Valley',
    isFeatured: false,
};

describe('Events & EventDetails — integração com APIs reais (DT-44b)', () => {
    it('renderiza listagem de eventos a partir de GET /api/events', async () => {
        server.use(
            http.get(`*${API_URLS.EVENTS}`, () =>
                HttpResponse.json({
                    success: true,
                    data: {
                        content: [sampleEvent, relatedEvent],
                        page: 0,
                        size: 60,
                        totalElements: 2,
                        totalPages: 1,
                        last: true,
                    },
                }),
            ),
        );

        renderWithProviders(<Events />);

        expect(await screen.findByText('Anime Friends 2026')).toBeInTheDocument();
        expect(screen.getByText('CCXP 2026 — Artists Valley')).toBeInTheDocument();
    });

    it('renderiza detalhes do evento e seção de eventos relacionados via GET /api/events/:id/related', async () => {
        server.use(
            http.get(`*${API_URLS.EVENTS}/evt-101`, () =>
                HttpResponse.json({
                    success: true,
                    data: sampleEvent,
                }),
            ),
            http.get(`*${API_URLS.EVENTS}/evt-101/related`, () =>
                HttpResponse.json({
                    success: true,
                    data: [relatedEvent],
                }),
            ),
        );

        render(
            <TestProviders>
                <MemoryRouter initialEntries={['/events/evt-101']}>
                    <Routes>
                        <Route path="/events/:eventId" element={<EventDetails />} />
                    </Routes>
                </MemoryRouter>
            </TestProviders>,
        );

        expect(await screen.findByRole('heading', { name: 'Anime Friends 2026' })).toBeInTheDocument();
        expect(await screen.findByText('CCXP 2026 — Artists Valley')).toBeInTheDocument();
        expect(screen.getByText('15h — Painel Toonlira')).toBeInTheDocument();
    });
});
