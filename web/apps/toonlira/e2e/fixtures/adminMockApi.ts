import type { Page, Route } from '@playwright/test';

import { installMockApi, type MockApiController } from './mockApi';

export interface AdminMockState {
    users: Array<{
        id: string;
        name: string;
        email: string;
        photoUrl: string | null;
        role: string;
        banned: boolean;
        bannedAt: string | null;
        bannedReason: string | null;
        bannedUntil: string | null;
        verified: boolean;
        createdAt: string;
        updatedAt: string | null;
    }>;
    groups: Array<{
        id: string;
        name: string;
        nameI18n: Record<string, string>;
        username: string;
        description: string;
        descriptionI18n: Record<string, string>;
        status: string;
        rating: number;
        popularity: string;
        foundedYear: number;
        totalTitles: number;
        membersCount: number;
        genres: string[];
        focusTags: string[];
        members: Array<{
            userId: string;
            userName: string;
            userEmail: string;
            role: string;
            type: string;
            joinedAt: string;
        }>;
        createdAt: string;
    }>;
    titles: Array<{
        id: string;
        name: Record<string, string>;
        type: string;
        status: string;
        synopsis: Record<string, string>;
        cover: string;
        genres: string[];
        adult: boolean;
        ratingAverage: number;
        ratingCount: number;
        chaptersCount: number;
        authors: unknown[];
        publishers: unknown[];
        stores: unknown[];
        createdAt: string;
    }>;
    authors: Array<{
        id: number;
        name: string;
        slug: string;
        nationality?: string;
        aliases: Array<{ name: string; type: string }>;
    }>;
    publishers: Array<{
        id: number;
        name: string;
        slug: string;
        country?: string;
        website?: string;
        aliases: Array<{ name: string; type: string }>;
    }>;
    stores: Array<{
        id: string;
        name: Record<string, string>;
        website: string;
        logo: string | null;
        icon: string | null;
        status: string;
        displayOrder: number;
    }>;
    tags: Array<{
        value: number;
        label: Record<string, string>;
    }>;
    chapters: Array<{
        id: string;
        titleId: string;
        titleName: string;
        title: string;
        number: string;
        displayOrder: number;
        description: string | null;
        status: 'DRAFT' | 'PUBLISHED' | 'SCHEDULED' | 'HIDDEN';
        contentLanguage: string;
        pagesCount: number;
        readyPagesCount: number;
        reads: number;
        completionRate: number;
        publishedAt: string | null;
        scheduledAt: string | null;
        createdAt: string;
        updatedAt: string;
        createdBy: string;
        updatedBy: string | null;
        deletedAt: string | null;
        pages: Array<{
            id: string;
            chapterId: string;
            order: number;
            originalFilename: string;
            imageUrl: string;
            thumbnailUrl: string;
            width: number;
            height: number;
            format: 'webp';
            sizeBytes: number;
            status: 'READY';
            errorMessage: null;
            uploadedAt: string;
        }>;
    }>;
    news: Array<{
        id: string;
        slug: string;
        title: Record<string, string>;
        subtitle: Record<string, string>;
        excerpt: Record<string, string>;
        category: string;
        tags: string[];
        readTime: number;
        views: number;
        isExclusive: boolean;
        isFeatured: boolean;
        status: 'DRAFT' | 'PUBLISHED' | 'SCHEDULED' | 'ARCHIVED';
        createdAt: string;
        updatedAt: string;
    }>;
    events: Array<{
        id: string;
        title: Record<string, string>;
        subtitle: Record<string, string>;
        description: Record<string, string>;
        status: string;
        type: string;
        timeline: string;
        startDate: string;
        endDate: string;
        participants: number;
        isFeatured: boolean;
        createdAt: string;
    }>;
    payments: Array<{
        id: string;
        userId: string;
        amount: number;
        currency: string;
        status: string;
        paymentMethod: string;
        description: string;
        referenceType: string;
        referenceId: string;
        paidAt: string | null;
        createdAt: string;
    }>;
    subscriptions: Array<{
        id: string;
        userId: string;
        planId: string;
        planPeriod: string;
        planPriceInCents: number;
        status: string;
        startDate: string;
        endDate: string;
        createdAt: string;
    }>;
    plans: Array<{
        id: string;
        period: string;
        name: string;
        description: string;
        priceInCents: number;
        features: string[];
        active: boolean;
    }>;
    subscriptionLogs: Record<
        string,
        Array<{
            id: string;
            subscriptionId: string;
            userId: string;
            action: string;
            performedBy: string;
            details: string;
            createdAt: string;
        }>
    >;
}

export interface AdminMockController {
    base: MockApiController;
    admin: AdminMockState;
}

const wrap = <T>(data: T) => ({ success: true, data });
const wrapPage = <T>(content: T[], page = 0, size = 20) => ({
    success: true,
    data: {
        content,
        page,
        size,
        totalElements: content.length,
        totalPages: content.length > 0 ? 1 : 0,
        last: true,
    },
});

const fulfillJson = (route: Route, body: unknown, status = 200) =>
    route.fulfill({
        status,
        contentType: 'application/json',
        body: JSON.stringify(body),
    });

const SVG_THUMB =
    'data:image/svg+xml;utf8,' +
    encodeURIComponent('<svg xmlns="http://www.w3.org/2000/svg" width="200" height="300"><rect width="200" height="300" fill="#222"/><text x="100" y="150" fill="#ddda2a" text-anchor="middle">IMG</text></svg>');

export async function installAdminMockApi(
    page: Page,
    options: { authenticated?: boolean; role?: 'MEMBER' | 'MODERATOR' | 'ADMIN' } = {},
): Promise<AdminMockController> {
    const role = options.role ?? 'ADMIN';
    const base = await installMockApi(page, {
        authenticated: options.authenticated ?? true,
        role,
    });

    const admin: AdminMockState = {
        users: [
            {
                id: 'usr-1',
                name: 'Casca Membro',
                email: 'casca@toonlira.com',
                photoUrl: null,
                role: 'MEMBER',
                banned: false,
                bannedAt: null,
                bannedReason: null,
                bannedUntil: null,
                verified: true,
                createdAt: '2026-01-10T10:00:00Z',
                updatedAt: '2026-01-10T10:00:00Z',
            },
            {
                id: 'usr-2',
                name: 'Griffith Mod',
                email: 'griffith@toonlira.com',
                photoUrl: null,
                role: 'MODERATOR',
                banned: false,
                bannedAt: null,
                bannedReason: null,
                bannedUntil: null,
                verified: true,
                createdAt: '2026-01-15T10:00:00Z',
                updatedAt: '2026-01-15T10:00:00Z',
            },
        ],
        groups: [
            {
                id: 'grp-1',
                name: 'Falcão Scans',
                nameI18n: { 'pt-BR': 'Falcão Scans' },
                username: 'falcao-scans',
                description: 'Grupo dedicado a mangás seinen.',
                descriptionI18n: { 'pt-BR': 'Grupo dedicado a mangás seinen.' },
                status: 'active',
                rating: 4.8,
                popularity: 'HIGH',
                foundedYear: 2020,
                totalTitles: 12,
                membersCount: 1,
                genres: ['Seinen'],
                focusTags: ['seinen'],
                members: [
                    {
                        userId: 'usr-1',
                        userName: 'Casca Membro',
                        userEmail: 'casca@toonlira.com',
                        role: 'LIDER',
                        type: 'MEMBER',
                        joinedAt: '2026-01-10T10:00:00Z',
                    },
                ],
                createdAt: '2026-01-05T10:00:00Z',
            },
        ],
        titles: [
            {
                id: 'title-berserk',
                name: { 'pt-BR': 'Berserk' },
                type: 'MANGA',
                status: 'ONGOING',
                synopsis: { 'pt-BR': 'Fantasia sombria clássica.' },
                cover: SVG_THUMB,
                genres: ['seinen'],
                adult: false,
                ratingAverage: 4.9,
                ratingCount: 120,
                chaptersCount: 2,
                authors: [],
                publishers: [],
                stores: [],
                createdAt: '2026-01-01T10:00:00Z',
            },
        ],
        authors: [
            {
                id: 10,
                name: 'Kentaro Miura',
                slug: 'kentaro-miura',
                nationality: 'JP',
                aliases: [],
            },
        ],
        publishers: [
            {
                id: 20,
                name: 'Hakusensha',
                slug: 'hakusensha',
                country: 'JP',
                website: 'https://www.hakusensha.co.jp',
                aliases: [],
            },
        ],
        stores: [
            {
                id: 'store-1',
                name: { 'pt-BR': 'Panini Store' },
                website: 'https://panini.com.br',
                logo: null,
                icon: null,
                status: 'ACTIVE',
                displayOrder: 1,
            },
        ],
        tags: [
            { value: 30, label: { 'pt-BR': 'Seinen', 'en-US': 'Seinen' } },
            { value: 31, label: { 'pt-BR': 'Ação', 'en-US': 'Action' } },
        ],
        chapters: [
            {
                id: 'ch-101',
                titleId: 'title-berserk',
                titleName: 'Berserk',
                title: 'O Espadachim Negro',
                number: '1',
                displayOrder: 1,
                description: null,
                status: 'PUBLISHED',
                contentLanguage: 'pt-BR',
                pagesCount: 2,
                readyPagesCount: 2,
                reads: 450,
                completionRate: 82.5,
                publishedAt: '2026-02-01T10:00:00Z',
                scheduledAt: null,
                createdAt: '2026-02-01T09:00:00Z',
                updatedAt: '2026-02-01T10:00:00Z',
                createdBy: 'admin-1',
                updatedBy: null,
                deletedAt: null,
                pages: [
                    {
                        id: 'pg-1',
                        chapterId: 'ch-101',
                        order: 1,
                        originalFilename: '01.webp',
                        imageUrl: SVG_THUMB,
                        thumbnailUrl: SVG_THUMB,
                        width: 800,
                        height: 1200,
                        format: 'webp',
                        sizeBytes: 120000,
                        status: 'READY',
                        errorMessage: null,
                        uploadedAt: '2026-02-01T09:00:00Z',
                    },
                ],
            },
            {
                id: 'ch-102',
                titleId: 'title-berserk',
                titleName: 'Berserk',
                title: 'A Marca do Sacrifício',
                number: '2',
                displayOrder: 2,
                description: null,
                status: 'DRAFT',
                contentLanguage: 'pt-BR',
                pagesCount: 1,
                readyPagesCount: 1,
                reads: 15,
                completionRate: 40,
                publishedAt: null,
                scheduledAt: null,
                createdAt: '2026-02-02T09:00:00Z',
                updatedAt: '2026-02-02T10:00:00Z',
                createdBy: 'admin-1',
                updatedBy: null,
                deletedAt: null,
                pages: [],
            },
        ],
        news: [
            {
                id: 'news-1',
                slug: 'novo-volume-berserk',
                title: { 'pt-BR': 'Novo volume anunciado' },
                subtitle: { 'pt-BR': 'Chega no próximo trimestre' },
                excerpt: { 'pt-BR': 'Resumo da notícia.' },
                category: 'PRINCIPAIS',
                tags: ['seinen'],
                readTime: 4,
                views: 120,
                isExclusive: false,
                isFeatured: true,
                status: 'DRAFT',
                createdAt: '2026-02-10T10:00:00Z',
                updatedAt: '2026-02-10T10:00:00Z',
            },
        ],
        events: [
            {
                id: 'evt-1',
                title: { 'pt-BR': 'Anime Friends 2026' },
                subtitle: { 'pt-BR': 'Encontro anual' },
                description: { 'pt-BR': 'Maior evento de cultura pop.' },
                status: 'COMING_SOON',
                type: 'CONVENCAO',
                timeline: 'UPCOMING',
                startDate: '2026-07-10T10:00:00Z',
                endDate: '2026-07-13T20:00:00Z',
                participants: 500,
                isFeatured: true,
                createdAt: '2026-02-01T10:00:00Z',
            },
        ],
        payments: [
            {
                id: 'pay-1',
                userId: 'usr-1',
                amount: 100.5,
                currency: 'BRL',
                status: 'PENDING',
                paymentMethod: 'PIX',
                description: 'Plano Mensal Premium',
                referenceType: 'SUBSCRIPTION',
                referenceId: 'sub-1',
                paidAt: null,
                createdAt: '2026-03-01T10:00:00Z',
            },
        ],
        subscriptions: [
            {
                id: 'sub-1',
                userId: 'usr-1',
                planId: 'plan-1',
                planPeriod: 'MONTHLY',
                planPriceInCents: 1990,
                status: 'ACTIVE',
                startDate: '2026-03-01T00:00:00Z',
                endDate: '2026-04-01T00:00:00Z',
                createdAt: '2026-03-01T00:00:00Z',
            },
        ],
        plans: [
            {
                id: 'plan-1',
                period: 'MONTHLY',
                name: 'Plano Mensal',
                description: 'Acesso completo sem anúncios',
                priceInCents: 1990,
                features: ['Sem anúncios', 'Leitura antecipada'],
                active: true,
            },
        ],
        subscriptionLogs: {
            'sub-1': [
                {
                    id: 'log-1',
                    subscriptionId: 'sub-1',
                    userId: 'usr-1',
                    action: 'GRANTED',
                    performedBy: 'admin-1',
                    details: 'Assinatura concedida via painel admin',
                    createdAt: '2026-03-01T10:00:00Z',
                },
            ],
        },
    };

    // Ancorado à raiz do domínio para nunca interceptar módulos Vite (/src/.../api/admin/...)
    await page.route(/^https?:\/\/[^/]+\/api\/(?:admin\/|tags|labels|authors|publishers)/, async (route: Route) => {
        const req = route.request();
        const url = new URL(req.url());
        const path = url.pathname;
        const method = req.method();

        // --- Dashboard Overview ---
        if (path === '/api/admin/dashboard/metrics' && method === 'GET') {
            return fulfillJson(
                route,
                wrap({
                    totalUsers: admin.users.length,
                    totalTitles: admin.titles.length,
                    totalGroups: admin.groups.length,
                    totalNews: admin.news.length,
                    totalEvents: admin.events.length,
                    bannedUsers: admin.users.filter(u => u.banned).length,
                    usersByRole: { ADMIN: 1, MODERATOR: 1, MEMBER: admin.users.length },
                }),
            );
        }

        if (path === '/api/admin/dashboard/content-metrics' && method === 'GET') {
            return fulfillJson(
                route,
                wrap({
                    titlesByStatus: { ONGOING: admin.titles.length },
                    eventsByStatus: { COMING_SOON: admin.events.length },
                    topTitles: [
                        {
                            id: 'title-berserk',
                            name: 'Berserk',
                            cover: SVG_THUMB,
                            type: 'MANGA',
                            ratingAverage: 4.9,
                            ratingCount: 120,
                        },
                    ],
                }),
            );
        }

        // --- Labels ---
        if (path === '/api/labels' || path === '/api/labels/admin') {
            const type = url.searchParams.get('type') ?? '';
            const map: Record<string, Array<{ value: string; label: string }>> = {
                NEWS_CATEGORY: [{ value: 'PRINCIPAIS', label: 'Principais' }, { value: 'LANCAMENTOS', label: 'Lançamentos' }],
                EVENT_TYPE: [{ value: 'CONVENCAO', label: 'Convenção' }],
                EVENT_STATUS: [{ value: 'COMING_SOON', label: 'Em Breve' }, { value: 'ONGOING', label: 'Em Andamento' }],
                EVENT_TIMELINE: [{ value: 'UPCOMING', label: 'Próximo' }],
            };
            return fulfillJson(route, wrap(map[type] ?? [{ value: 'PRINCIPAIS', label: 'Principais' }]));
        }

        // --- Tags ---
        if (path === '/api/tags/admin' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.tags));
        }
        if (path === '/api/tags' && method === 'GET') {
            return fulfillJson(route, wrap(admin.tags.map(t => ({ value: t.value, label: t.label['pt-BR'] ?? '' }))));
        }
        if (path === '/api/tags' && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as { label?: Record<string, string> };
            const nextId = Math.max(30, ...admin.tags.map(t => t.value)) + 1;
            const labelMap = body.label ?? { 'pt-BR': 'Nova Tag' };
            const created = { value: nextId, label: labelMap };
            admin.tags = [...admin.tags, created];
            return fulfillJson(route, wrap({ value: nextId, label: labelMap['pt-BR'] ?? '' }), 201);
        }
        const tagDeleteMatch = path.match(/^\/api\/tags\/([^/]+)$/);
        if (tagDeleteMatch && method === 'DELETE') {
            const id = Number(tagDeleteMatch[1]);
            admin.tags = admin.tags.filter(t => t.value !== id);
            return route.fulfill({ status: 204 });
        }

        // --- Users ---
        if (path === '/api/admin/users' && method === 'GET') {
            const q = (url.searchParams.get('search') ?? '').toLowerCase();
            const filtered = q ? admin.users.filter(u => u.name.toLowerCase().includes(q) || u.email.toLowerCase().includes(q)) : admin.users;
            return fulfillJson(route, wrapPage(filtered));
        }
        const userRoleMatch = path.match(/^\/api\/admin\/users\/([^/]+)\/role$/);
        if (userRoleMatch && method === 'PATCH') {
            const body = (req.postDataJSON() ?? {}) as { role?: string };
            admin.users = admin.users.map(u => (u.id === userRoleMatch[1] ? { ...u, role: body.role ?? u.role } : u));
            return fulfillJson(route, wrap(admin.users.find(u => u.id === userRoleMatch[1])));
        }
        const userBanMatch = path.match(/^\/api\/admin\/users\/([^/]+)\/ban$/);
        if (userBanMatch && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as { reason?: string; bannedUntil?: string | null };
            admin.users = admin.users.map(u =>
                u.id === userBanMatch[1] ? { ...u, banned: true, bannedReason: body.reason ?? 'Motivo', bannedUntil: body.bannedUntil ?? null } : u,
            );
            return fulfillJson(route, wrap(admin.users.find(u => u.id === userBanMatch[1])));
        }
        if (userBanMatch && method === 'DELETE') {
            admin.users = admin.users.map(u => (u.id === userBanMatch[1] ? { ...u, banned: false, bannedReason: null, bannedUntil: null } : u));
            return fulfillJson(route, wrap(admin.users.find(u => u.id === userBanMatch[1])));
        }
        const userIdMatch = path.match(/^\/api\/admin\/users\/([^/]+)$/);
        if (userIdMatch && method === 'GET') {
            const found = admin.users.find(u => u.id === userIdMatch[1]) ?? admin.users[0];
            return fulfillJson(route, wrap(found));
        }
        if (userIdMatch && method === 'DELETE') {
            admin.users = admin.users.filter(u => u.id !== userIdMatch[1]);
            return route.fulfill({ status: 204 });
        }

        // --- Groups ---
        if (path === '/api/admin/groups' && method === 'GET') {
            return fulfillJson(
                route,
                wrapPage(admin.groups.map(g => ({ ...g, name: g.nameI18n, description: g.descriptionI18n }))),
            );
        }
        const groupIdMatch = path.match(/^\/api\/admin\/groups\/([^/]+)$/);
        if (groupIdMatch && method === 'GET') {
            const found = admin.groups.find(g => g.id === groupIdMatch[1]) ?? admin.groups[0];
            return fulfillJson(route, wrap(found));
        }
        if (groupIdMatch && method === 'PATCH') {
            const body = (req.postDataJSON() ?? {}) as { name?: string | Record<string, string>; description?: string | Record<string, string> };
            admin.groups = admin.groups.map(g => {
                if (g.id !== groupIdMatch[1]) return g;
                const nextName = typeof body.name === 'object' && body.name !== null ? (body.name['pt-BR'] ?? g.name) : (body.name ?? g.name);
                return { ...g, name: nextName, nameI18n: { ...g.nameI18n, 'pt-BR': nextName } };
            });
            return fulfillJson(route, wrap(admin.groups.find(g => g.id === groupIdMatch[1])));
        }
        if (groupIdMatch && method === 'DELETE') {
            admin.groups = admin.groups.filter(g => g.id !== groupIdMatch[1]);
            return route.fulfill({ status: 204 });
        }

        // --- Titles ---
        if (path === '/api/admin/titles' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.titles));
        }
        const titleIdMatch = path.match(/^\/api\/admin\/titles\/([^/]+)$/);
        if (titleIdMatch && method === 'DELETE') {
            admin.titles = admin.titles.filter(t => t.id !== titleIdMatch[1]);
            return route.fulfill({ status: 204 });
        }

        // --- Authors (read via /api/authors, write via /api/admin/authors) ---
        if ((path === '/api/authors' || path === '/api/admin/authors') && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.authors));
        }
        if (path === '/api/admin/authors' && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as { name?: string; nationality?: string };
            const nextId = Math.max(10, ...admin.authors.map(a => a.id)) + 1;
            const created = {
                id: nextId,
                name: body.name ?? 'Novo Autor',
                slug: (body.name ?? 'novo-autor').toLowerCase().replace(/\s+/g, '-'),
                nationality: body.nationality ?? 'JP',
                aliases: [],
            };
            admin.authors = [...admin.authors, created];
            return fulfillJson(route, wrap(created), 201);
        }
        const authorIdMatch = path.match(/^\/api\/admin\/authors\/([^/]+)$/);
        if (authorIdMatch && (method === 'PUT' || method === 'PATCH')) {
            const id = Number(authorIdMatch[1]);
            const body = (req.postDataJSON() ?? {}) as { name?: string };
            admin.authors = admin.authors.map(a => (a.id === id ? { ...a, name: body.name ?? a.name } : a));
            return fulfillJson(route, wrap(admin.authors.find(a => a.id === id)));
        }
        if (authorIdMatch && method === 'DELETE') {
            const id = Number(authorIdMatch[1]);
            admin.authors = admin.authors.filter(a => a.id !== id);
            return route.fulfill({ status: 204 });
        }

        // --- Publishers (read via /api/publishers, write via /api/admin/publishers) ---
        if ((path === '/api/publishers' || path === '/api/admin/publishers') && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.publishers));
        }
        if (path === '/api/admin/publishers' && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as { name?: string; country?: string; website?: string };
            const nextId = Math.max(20, ...admin.publishers.map(p => p.id)) + 1;
            const created = {
                id: nextId,
                name: body.name ?? 'Nova Editora',
                slug: (body.name ?? 'nova-editora').toLowerCase().replace(/\s+/g, '-'),
                country: body.country ?? 'JP',
                website: body.website ?? '',
                aliases: [],
            };
            admin.publishers = [...admin.publishers, created];
            return fulfillJson(route, wrap(created), 201);
        }
        const pubIdMatch = path.match(/^\/api\/admin\/publishers\/([^/]+)$/);
        if (pubIdMatch && (method === 'PUT' || method === 'PATCH')) {
            const id = Number(pubIdMatch[1]);
            const body = (req.postDataJSON() ?? {}) as { name?: string };
            admin.publishers = admin.publishers.map(p => (p.id === id ? { ...p, name: body.name ?? p.name } : p));
            return fulfillJson(route, wrap(admin.publishers.find(p => p.id === id)));
        }
        if (pubIdMatch && method === 'DELETE') {
            const id = Number(pubIdMatch[1]);
            admin.publishers = admin.publishers.filter(p => p.id !== id);
            return route.fulfill({ status: 204 });
        }

        // --- Stores ---
        if (path === '/api/admin/stores' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.stores));
        }
        if (path === '/api/admin/stores' && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as { name?: Record<string, string>; website?: string };
            const created = {
                id: `store-${Date.now()}`,
                name: body.name ?? { 'pt-BR': 'Nova Loja' },
                website: body.website ?? 'https://loja.test',
                logo: null,
                icon: null,
                status: 'ACTIVE',
                displayOrder: admin.stores.length + 1,
            };
            admin.stores = [...admin.stores, created];
            return fulfillJson(route, wrap(created), 201);
        }
        const storeIdMatch = path.match(/^\/api\/admin\/stores\/([^/]+)$/);
        if (storeIdMatch && method === 'DELETE') {
            admin.stores = admin.stores.filter(s => s.id !== storeIdMatch[1]);
            return route.fulfill({ status: 204 });
        }

        // --- Chapters & Analytics ---
        if (path === '/api/admin/chapters/metrics' && method === 'GET') {
            return fulfillJson(
                route,
                wrap({
                    totalReads: 465,
                    uniqueReaders: 310,
                    avgCompletionRate: 78.5,
                    avgReadDurationSeconds: 210,
                    bounceRate: 12.4,
                    timeseries: [{ date: '2026-03-01', reads: 200, uniqueReaders: 150, completions: 140 }],
                    topChapters: [{ chapterId: 'ch-101', titleName: 'Berserk', chapterNumber: '1', chapterTitle: 'O Espadachim Negro', reads: 450, completionRate: 82 }],
                }),
            );
        }
        if (path === '/api/admin/chapters' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.chapters));
        }
        const chapterPagesMatch = path.match(/^\/api\/admin\/chapters\/([^/]+)\/pages$/);
        if (chapterPagesMatch && method === 'GET') {
            const found = admin.chapters.find(c => c.id === chapterPagesMatch[1]);
            return fulfillJson(route, wrap(found?.pages ?? []));
        }
        const chapterIdMatch = path.match(/^\/api\/admin\/chapters\/([^/]+)$/);
        if (chapterIdMatch && method === 'GET') {
            const found = admin.chapters.find(c => c.id === chapterIdMatch[1]) ?? admin.chapters[0];
            return fulfillJson(route, wrap(found));
        }
        if (chapterIdMatch && method === 'DELETE') {
            admin.chapters = admin.chapters.filter(c => c.id !== chapterIdMatch[1]);
            return route.fulfill({ status: 204 });
        }

        // --- News ---
        if (path === '/api/admin/news' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.news));
        }
        const newsIdMatch = path.match(/^\/api\/admin\/news\/([^/]+)$/);
        if (newsIdMatch && method === 'DELETE') {
            admin.news = admin.news.filter(n => n.id !== newsIdMatch[1]);
            return route.fulfill({ status: 204 });
        }

        // --- Events ---
        if (path === '/api/admin/events' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.events));
        }
        const eventIdMatch = path.match(/^\/api\/admin\/events\/([^/]+)$/);
        if (eventIdMatch && method === 'DELETE') {
            admin.events = admin.events.filter(e => e.id !== eventIdMatch[1]);
            return route.fulfill({ status: 204 });
        }

        // --- Payments ---
        if (path === '/api/admin/payments/summary' && method === 'GET') {
            return fulfillJson(
                route,
                wrap({
                    totalPayments: admin.payments.length,
                    totalRevenue: 250,
                    pendingRevenue: 100.5,
                    countsByStatus: {
                        PENDING: admin.payments.filter(p => p.status === 'PENDING').length,
                        COMPLETED: admin.payments.filter(p => p.status === 'COMPLETED').length,
                        FAILED: admin.payments.filter(p => p.status === 'FAILED').length,
                        REFUNDED: admin.payments.filter(p => p.status === 'REFUNDED').length,
                    },
                    amountsByStatus: { PENDING: 100.5, COMPLETED: 0, FAILED: 0, REFUNDED: 0 },
                }),
            );
        }
        if (path === '/api/admin/payments/revenue-series' && method === 'GET') {
            return fulfillJson(
                route,
                wrap({
                    entries: [{ yearMonth: '2026-03', revenue: 250, count: 1, growthPercent: 10 }],
                    totalRevenue: 250,
                    totalTransactions: 1,
                }),
            );
        }
        if (path === '/api/admin/payments' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.payments));
        }
        const payStatusMatch = path.match(/^\/api\/admin\/payments\/([^/]+)\/status$/);
        if (payStatusMatch && method === 'PATCH') {
            const body = (req.postDataJSON() ?? {}) as { status?: string };
            admin.payments = admin.payments.map(p => (p.id === payStatusMatch[1] ? { ...p, status: body.status ?? p.status } : p));
            return fulfillJson(route, wrap(admin.payments.find(p => p.id === payStatusMatch[1])));
        }
        const payIdMatch = path.match(/^\/api\/admin\/payments\/([^/]+)$/);
        if (payIdMatch && method === 'DELETE') {
            admin.payments = admin.payments.map(p => (p.id === payIdMatch[1] ? { ...p, status: 'FAILED' } : p));
            return route.fulfill({ status: 204 });
        }

        // --- Subscriptions ---
        if (path === '/api/admin/subscriptions/summary' && method === 'GET') {
            return fulfillJson(
                route,
                wrap({
                    totalActive: admin.subscriptions.filter(s => s.status === 'ACTIVE').length,
                    totalExpired: 0,
                    totalCancelled: admin.subscriptions.filter(s => s.status === 'CANCELLED').length,
                }),
            );
        }
        if (path === '/api/admin/subscriptions/growth-series' && method === 'GET') {
            return fulfillJson(
                route,
                wrap({
                    entries: [{ yearMonth: '2026-03', newSubscriptions: 5, cancelledSubscriptions: 1, netGrowth: 4 }],
                    totalNew: 5,
                    totalCancelled: 1,
                }),
            );
        }
        if (path === '/api/admin/subscriptions/plans' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.plans));
        }
        if (path === '/api/admin/subscriptions' && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.subscriptions));
        }
        const subLogsMatch = path.match(/^\/api\/admin\/subscriptions\/([^/]+)\/logs$/);
        if (subLogsMatch && method === 'GET') {
            return fulfillJson(route, wrapPage(admin.subscriptionLogs[subLogsMatch[1]] ?? []));
        }
        const subRevokeMatch = path.match(/^\/api\/admin\/subscriptions\/([^/]+)\/revoke$/);
        if (subRevokeMatch && method === 'POST') {
            admin.subscriptions = admin.subscriptions.map(s => (s.id === subRevokeMatch[1] ? { ...s, status: 'CANCELLED' } : s));
            return fulfillJson(route, wrap(admin.subscriptions.find(s => s.id === subRevokeMatch[1])));
        }

        return fulfillJson(route, wrapPage([]));
    });

    return { base, admin };
}
