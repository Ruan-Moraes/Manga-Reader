import type { Page, Route } from '@playwright/test';

export interface MockUserSession {
    userId: string;
    name: string;
    email: string;
    role: string;
    photoUrl?: string;
    adultContentPreference?: 'BLUR' | 'SHOW' | 'HIDE';
}

export interface MockLibraryItem {
    titleId: string;
    name: string;
    cover: string;
    type: string;
    list: 'Lendo' | 'Quero Ler' | 'Concluído';
    savedAt: string;
    adult?: boolean;
}

export interface MockCommentDto {
    id: string;
    targetType: string;
    targetId: string;
    parentCommentId: string | null;
    userId: string;
    userName: string;
    userPhoto: string;
    isHighlighted: boolean;
    edited: boolean;
    createdAt: string;
    updatedAt: string;
    textContent: string;
    imageContent: string | null;
    upvotes: number;
    downvotes: number;
    replyCount: number;
}

export interface MockForumTopicDto {
    id: string;
    title: string;
    content: string;
    author: {
        id: string;
        name: string;
        avatar: string;
        role: string;
        postCount: number;
        joinedAt: string;
    };
    category: string;
    tags: string[];
    createdAt: string;
    lastActivityAt: string;
    viewCount: number;
    replyCount: number;
    upvotes: number;
    downvotes: number;
    isPinned: boolean;
    isLocked: boolean;
    isSolved: boolean;
    replies: unknown[];
}

export interface MockApiController {
    state: {
        authenticated: boolean;
        user: MockUserSession;
        bio: string;
        username: string;
        verified: boolean;
        expireNextLibraryRequest: boolean;
        refreshCount: number;
        logoutCount: number;
        libraryItems: MockLibraryItem[];
        topics: MockForumTopicDto[];
        rootComments: Record<string, MockCommentDto[]>;
        childComments: Record<string, MockCommentDto[]>;
    };
    seedSessionInStorage: () => Promise<void>;
}

const SVG_PAGE_1 =
    'data:image/svg+xml;utf8,' +
    encodeURIComponent(
        '<svg xmlns="http://www.w3.org/2000/svg" width="800" height="1200" viewBox="0 0 800 1200"><rect width="800" height="1200" fill="#181818"/><text x="400" y="600" fill="#ddda2a" font-size="64" text-anchor="middle">Pagina 1</text></svg>',
    );

const SVG_PAGE_2 =
    'data:image/svg+xml;utf8,' +
    encodeURIComponent(
        '<svg xmlns="http://www.w3.org/2000/svg" width="800" height="1200" viewBox="0 0 800 1200"><rect width="800" height="1200" fill="#222222"/><text x="400" y="600" fill="#ddda2a" font-size="64" text-anchor="middle">Pagina 2</text></svg>',
    );

const SVG_COVER =
    'data:image/svg+xml;utf8,' +
    encodeURIComponent(
        '<svg xmlns="http://www.w3.org/2000/svg" width="400" height="600" viewBox="0 0 400 600"><rect width="400" height="600" fill="#1f1f1f"/><text x="200" y="300" fill="#ddda2a" font-size="36" text-anchor="middle">Berserk</text></svg>',
    );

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

export async function installMockApi(
    page: Page,
    options: { authenticated?: boolean; role?: 'MEMBER' | 'MODERATOR' | 'ADMIN' } = {},
): Promise<MockApiController> {
    const role = options.role ?? 'MEMBER';
    const state: MockApiController['state'] = {
        authenticated: options.authenticated ?? false,
        user: {
            userId: role === 'ADMIN' ? 'admin-1' : role === 'MODERATOR' ? 'mod-1' : 'user-1',
            name: role === 'ADMIN' ? 'Admin E2E' : role === 'MODERATOR' ? 'Moderador E2E' : 'Leitor E2E',
            email: role === 'ADMIN' ? 'admin@toonlira.com' : role === 'MODERATOR' ? 'mod@toonlira.com' : 'leitor@toonlira.com',
            role,
            photoUrl: '',
            adultContentPreference: 'BLUR',
        },
        bio: 'Leitor voraz de seinen e fantasia sombria.',
        username: 'leitor_e2e',
        verified: true,
        expireNextLibraryRequest: false,
        refreshCount: 0,
        logoutCount: 0,
        libraryItems: [
            {
                titleId: 'title-berserk',
                name: 'Berserk',
                cover: SVG_COVER,
                type: 'MANGA',
                list: 'Lendo',
                savedAt: '2026-03-01T10:00:00Z',
                adult: false,
            },
            {
                titleId: 'title-vagabond',
                name: 'Vagabond',
                cover: SVG_COVER,
                type: 'MANGA',
                list: 'Concluído',
                savedAt: '2026-02-15T10:00:00Z',
                adult: false,
            },
        ],
        topics: [
            {
                id: 'topic-42',
                title: 'Análise do Arco da Era de Ouro',
                content: 'Discussão aprofundada sobre a narrativa e construção de personagens.',
                author: {
                    id: 'user-2',
                    name: 'Guts Espadachim',
                    avatar: '',
                    role: 'member',
                    postCount: 15,
                    joinedAt: '2026-01-10',
                },
                category: 'Teorias',
                tags: ['teoria', 'seinen'],
                createdAt: '2026-03-10T10:00:00Z',
                lastActivityAt: '2026-03-10T12:00:00Z',
                viewCount: 280,
                replyCount: 2,
                upvotes: 24,
                downvotes: 1,
                isPinned: true,
                isLocked: false,
                isSolved: false,
                replies: [],
            },
        ],
        rootComments: {
            'topic-42': [
                {
                    id: 'root-c1',
                    targetType: 'FORUM_TOPIC',
                    targetId: 'topic-42',
                    parentCommentId: null,
                    userId: 'user-3',
                    userName: 'Casca',
                    userPhoto: '',
                    isHighlighted: false,
                    edited: false,
                    createdAt: '2026-03-10T11:00:00Z',
                    updatedAt: '2026-03-10T11:00:00Z',
                    textContent: 'Comentário raiz sobre o Eclipse.',
                    imageContent: null,
                    upvotes: 9,
                    downvotes: 0,
                    replyCount: 1,
                },
            ],
        },
        childComments: {
            'root-c1': [
                {
                    id: 'child-c2',
                    targetType: 'FORUM_TOPIC',
                    targetId: 'topic-42',
                    parentCommentId: 'root-c1',
                    userId: 'user-4',
                    userName: 'Judeau',
                    userPhoto: '',
                    isHighlighted: false,
                    edited: false,
                    createdAt: '2026-03-10T11:30:00Z',
                    updatedAt: '2026-03-10T11:30:00Z',
                    textContent: 'Resposta aninhada carregada sob demanda via lazy-load!',
                    imageContent: null,
                    upvotes: 5,
                    downvotes: 0,
                    replyCount: 0,
                },
            ],
        },
    };

    const titles = [
        {
            id: 'title-berserk',
            name: 'Berserk',
            type: 'MANGA',
            status: 'ONGOING',
            synopsis: 'Um espadachim solitário desafia o destino em um mundo sombrio.',
            cover: SVG_COVER,
            coverImage: SVG_COVER,
            genres: ['Seinen', 'Fantasia Sombria'],
            tags: [],
            chapters: [
                {
                    id: 'ch-1',
                    number: '1',
                    title: 'O Espadachim Negro',
                    releaseDate: '2026-01-01',
                    pages: '2',
                },
            ],
            chaptersCount: 1,
            latestChapterNumber: '1',
            popularity: 'HIGH',
            rating: 4.9,
            ratingAverage: 4.9,
            ratingCount: 14820,
            adult: false,
            author: 'Kentaro Miura',
            artist: 'Kentaro Miura',
            publisher: 'Hakusensha',
            authors: [
                { authorId: 1, name: 'Kentaro Miura', slug: 'kentaro-miura', role: 'AUTHOR' },
                { authorId: 1, name: 'Kentaro Miura', slug: 'kentaro-miura', role: 'ARTIST' },
            ],
            publishers: [{ publisherId: 1, name: 'Hakusensha', slug: 'hakusensha' }],
            createdAt: '2025-01-01T00:00:00Z',
            updatedAt: '2026-03-01T00:00:00Z',
        },
    ];

    const buildAuthPayload = (accessToken = 'e2e-access-token') => ({
        accessToken,
        refreshToken: null,
        userId: state.user.userId,
        name: state.user.name,
        email: state.user.email,
        role: state.user.role,
        photoUrl: state.user.photoUrl ?? null,
        adultContentPreference: state.user.adultContentPreference ?? 'BLUR',
    });

    const buildEnrichedProfile = (isOwner: boolean) => ({
        id: state.user.userId,
        name: state.user.name,
        username: state.username,
        bio: state.bio,
        verified: state.verified,
        photoUrl: state.user.photoUrl ?? '',
        bannerUrl: '',
        role: state.user.role,
        socialLinks: [],
        favoriteGenres: ['Seinen'],
        followersCount: 14,
        followingCount: 6,
        isFollowedByMe: false,
        createdAt: '2025-01-01T00:00:00Z',
        stats: {
            comments: 4,
            ratings: 2,
            libraryTotal: state.libraryItems.length,
            lendo: state.libraryItems.filter(i => i.list === 'Lendo').length,
            queroLer: state.libraryItems.filter(i => i.list === 'Quero Ler').length,
            concluido: state.libraryItems.filter(i => i.list === 'Concluído').length,
        },
        recommendations: [],
        recentComments: [],
        recentViewHistory: [],
        privacySettings: null,
        isOwner,
    });

    if (state.authenticated) {
        await page.addInitScript(user => {
            window.localStorage.setItem('toonlira:auth-user', JSON.stringify(user));
        }, state.user);
    }

    await page.route('http://localhost:8097**', route =>
        route.fulfill({ status: 200, contentType: 'application/javascript', body: '' }),
    );

    await page.route(/^https?:\/\/[^/]+\/api(?:\/|$|\?)/, async route => {
        const req = route.request();
        const method = req.method().toUpperCase();
        const url = new URL(req.url());
        const path = url.pathname;

        // --- Auth ---
        if (path === '/api/auth/sign-in' && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as { email?: string; password?: string };
            if (body.password === 'wrong-pass') {
                return fulfillJson(
                    route,
                    { success: false, code: 'AUTH_INVALID_CREDENTIALS', statusCode: 401 },
                    401,
                );
            }
            state.authenticated = true;
            if (body.email) {
                state.user.email = body.email;
            }
            return fulfillJson(route, wrap(buildAuthPayload('signed-in-token')));
        }

        if (path === '/api/auth/refresh' && method === 'POST') {
            state.refreshCount += 1;
            if (!state.authenticated) {
                return fulfillJson(
                    route,
                    { success: false, code: 'AUTH_REFRESH_TOKEN_EXPIRED', statusCode: 401 },
                    401,
                );
            }
            return fulfillJson(route, wrap({ accessToken: `refreshed-token-${state.refreshCount}`, refreshToken: null }));
        }

        if (path === '/api/auth/me' && method === 'GET') {
            if (!state.authenticated) {
                return fulfillJson(
                    route,
                    { success: false, code: 'AUTH_UNAUTHENTICATED', statusCode: 401 },
                    401,
                );
            }
            return fulfillJson(route, wrap(buildAuthPayload()));
        }

        if ((path === '/api/auth/logout' || path === '/api/auth/sign-out') && method === 'POST') {
            state.authenticated = false;
            state.logoutCount += 1;
            return route.fulfill({ status: 204 });
        }

        // --- Library ---
        if (path === '/api/library/counts' && method === 'GET') {
            return fulfillJson(
                route,
                wrap({
                    total: state.libraryItems.length,
                    lendo: state.libraryItems.filter(i => i.list === 'Lendo').length,
                    queroLer: state.libraryItems.filter(i => i.list === 'Quero Ler').length,
                    concluido: state.libraryItems.filter(i => i.list === 'Concluído').length,
                }),
            );
        }

        if ((path === '/api/library' || path.startsWith('/api/library/user/')) && method === 'GET') {
            if (path === '/api/library' && state.expireNextLibraryRequest) {
                state.expireNextLibraryRequest = false;
                return fulfillJson(
                    route,
                    { success: false, code: 'AUTH_TOKEN_EXPIRED', statusCode: 401 },
                    401,
                );
            }
            const listFilter = url.searchParams.get('list');
            const items = listFilter
                ? state.libraryItems.filter(item => item.list === listFilter)
                : state.libraryItems;
            return fulfillJson(route, wrapPage(items));
        }

        if (path === '/api/library' && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as { titleId?: string; list?: MockLibraryItem['list'] };
            const foundTitle = titles.find(t => t.id === body.titleId) ?? titles[0];
            const saved: MockLibraryItem = {
                titleId: foundTitle.id,
                name: foundTitle.name,
                cover: foundTitle.cover,
                type: foundTitle.type,
                list: body.list ?? 'Quero Ler',
                savedAt: new Date().toISOString(),
                adult: false,
            };
            state.libraryItems = [saved, ...state.libraryItems.filter(i => i.titleId !== saved.titleId)];
            return fulfillJson(route, wrap(saved), 201);
        }

        if (path.startsWith('/api/library/') && method === 'PATCH') {
            const titleId = decodeURIComponent(path.replace('/api/library/', ''));
            const body = (req.postDataJSON() ?? {}) as { list?: MockLibraryItem['list'] };
            state.libraryItems = state.libraryItems.map(item =>
                item.titleId === titleId && body.list ? { ...item, list: body.list } : item,
            );
            return route.fulfill({ status: 204 });
        }

        if (path.startsWith('/api/library/') && method === 'DELETE') {
            const titleId = decodeURIComponent(path.replace('/api/library/', ''));
            state.libraryItems = state.libraryItems.filter(item => item.titleId !== titleId);
            return route.fulfill({ status: 204 });
        }

        // --- Profile & Users ---
        if (path === '/api/users/me/profile' && method === 'GET') {
            return fulfillJson(route, wrap(buildEnrichedProfile(true)));
        }

        if (path.match(/^\/api\/users\/[^/]+\/profile$/) && method === 'GET') {
            const targetId = path.split('/')[3];
            return fulfillJson(route, wrap(buildEnrichedProfile(targetId === state.user.userId)));
        }

        if (path.match(/^\/api\/users\/[^/]+\/followed-groups$/) && method === 'GET') {
            return fulfillJson(
                route,
                wrap([
                    {
                        id: 'group-eclipse',
                        name: 'Scan Eclipse',
                        username: 'scaneclipse',
                        logo: null,
                        banner: null,
                        status: 'active',
                        totalTitles: 18,
                        focusTags: ['Seinen', 'Fantasia'],
                        verified: true,
                    },
                ]),
            );
        }

        if (path === '/api/users/me' && method === 'PATCH') {
            const body = (req.postDataJSON() ?? {}) as { name?: string; bio?: string; username?: string };
            if (body.name) state.user.name = body.name;
            if (body.bio !== undefined) state.bio = body.bio;
            if (body.username) state.username = body.username;
            return fulfillJson(
                route,
                wrap({
                    id: state.user.userId,
                    name: state.user.name,
                    bio: state.bio,
                    username: state.username,
                    photo: state.user.photoUrl ?? '',
                }),
            );
        }

        if (path.startsWith('/api/users/me/settings')) {
            return fulfillJson(
                route,
                wrap({
                    reader: {
                        direction: 'RTL',
                        mode: 'VERTICAL',
                        fit: 'WIDTH',
                        saturation: 100,
                        gap: 0,
                        background: 'DARK',
                        autoMarkRead: true,
                        preload: 3,
                    },
                    appearance: {
                        theme: 'DARK',
                        fontSize: 'DEFAULT',
                        density: 'COMFORTABLE',
                        animations: true,
                    },
                    locale: {
                        dateFormat: 'D_MON',
                        timezone: 'America/Sao_Paulo',
                    },
                    accessibility: {
                        reduceMotion: false,
                        highContrast: false,
                    },
                }),
            );
        }

        // --- Catalog, Search, Titles & Reader ---
        if (path === '/api/tags' && method === 'GET') {
            return fulfillJson(
                route,
                wrapPage([
                    { id: 1, value: 1, label: 'Seinen', slug: 'seinen' },
                    { id: 2, value: 2, label: 'Fantasia Sombria', slug: 'fantasia-sombria' },
                ]),
            );
        }

        if (path === '/api/search/suggestions' && method === 'GET') {
            const q = (url.searchParams.get('q') ?? '').toLowerCase();
            const matched = titles
                .filter(t => !q || t.name.toLowerCase().includes(q))
                .map(t => ({
                    id: t.id,
                    slug: null,
                    entityType: 'TITLE',
                    name: t.name,
                    image: t.cover,
                    matchedBy: 'PRIMARY_NAME',
                    matchedText: t.name,
                    roles: [],
                    workCount: 0,
                    titleType: t.type,
                    titleStatus: t.status,
                    adult: false,
                    primaryContributor: t.author,
                    country: null,
                }));
            return fulfillJson(
                route,
                wrap({
                    sections: matched.length > 0 ? [{ type: 'TITLE', totalElements: matched.length, items: matched }] : [],
                    totalElements: matched.length,
                }),
            );
        }

        if (path === '/api/search' && method === 'GET') {
            const q = (url.searchParams.get('q') ?? '').toLowerCase();
            const matched = titles
                .filter(t => !q || t.name.toLowerCase().includes(q))
                .map(t => ({
                    id: t.id,
                    slug: null,
                    entityType: 'TITLE',
                    name: t.name,
                    image: t.cover,
                    matchedBy: 'PRIMARY_NAME',
                    matchedText: t.name,
                    roles: [],
                    workCount: 0,
                    titleType: t.type,
                    titleStatus: t.status,
                    adult: false,
                    primaryContributor: t.author,
                    country: null,
                }));
            return fulfillJson(route, wrapPage(matched));
        }

        if ((path === '/api/titles/filter' || path === '/api/titles' || path === '/api/titles/search') && method === 'GET') {
            return fulfillJson(route, wrapPage(titles));
        }

        const readerMatch = path.match(/^\/api\/titles\/([^/]+)\/chapters\/([^/]+)\/reader$/);
        if (readerMatch && method === 'GET') {
            const [, titleId, chapterNum] = readerMatch;
            return fulfillJson(
                route,
                wrap({
                    id: 'ch-1',
                    titleId,
                    number: chapterNum,
                    title: 'O Espadachim Negro',
                    status: 'PUBLISHED',
                    pages: [
                        { id: 'p-1', order: 1, imageUrl: SVG_PAGE_1, thumbnailUrl: SVG_PAGE_1, width: 800, height: 1200 },
                        { id: 'p-2', order: 2, imageUrl: SVG_PAGE_2, thumbnailUrl: SVG_PAGE_2, width: 800, height: 1200 },
                    ],
                }),
            );
        }

        const chapterMetaMatch = path.match(/^\/api\/titles\/([^/]+)\/chapters\/([^/]+)$/);
        if (chapterMetaMatch && method === 'GET') {
            const [, , chapterNum] = chapterMetaMatch;
            return fulfillJson(
                route,
                wrap({
                    id: 'ch-1',
                    number: chapterNum,
                    title: 'O Espadachim Negro',
                    releaseDate: '2026-01-01',
                    pages: '2',
                }),
            );
        }

        if (path.match(/^\/api\/titles\/[^/]+\/chapters$/) && method === 'GET') {
            return fulfillJson(route, wrapPage(titles[0].chapters));
        }

        const titleMatch = path.match(/^\/api\/titles\/([^/]+)$/);
        if (titleMatch && method === 'GET') {
            const found = titles.find(t => t.id === titleMatch[1]) ?? { ...titles[0], id: titleMatch[1] };
            return fulfillJson(route, wrap(found));
        }

        // --- Reviews, Groups, Stores on Title / Profile ---
        if (path.match(/^\/api\/reviews\/title\/[^/]+\/average$/)) {
            return fulfillJson(route, wrap({ average: 4.9, count: 14820 }));
        }
        if (path.match(/^\/api\/reviews\/title\/[^/]+\/distribution$/)) {
            return fulfillJson(route, wrap({ star1: 10, star2: 20, star3: 70, star4: 700, star5: 14020, total: 14820 }));
        }
        if (path.startsWith('/api/reviews/')) {
            return fulfillJson(route, wrapPage([]));
        }
        if (path.startsWith('/api/groups/title/') || path.startsWith('/api/stores/title/')) {
            return fulfillJson(route, wrapPage([]));
        }

        // --- Forum & Comments ---
        if (path === '/api/forum' && method === 'GET') {
            return fulfillJson(route, wrapPage(state.topics));
        }

        if (path === '/api/forum' && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as {
                title?: string;
                content?: string;
                category?: string;
                tags?: string[];
            };
            const created: MockForumTopicDto = {
                id: `topic-${state.topics.length + 100}`,
                title: body.title ?? 'Novo Tópico',
                content: body.content ?? '',
                category: body.category ?? 'Geral',
                tags: body.tags ?? [],
                author: {
                    id: state.user.userId,
                    name: state.user.name,
                    avatar: '',
                    role: 'member',
                    postCount: 1,
                    joinedAt: '2026-01-01',
                },
                createdAt: new Date().toISOString(),
                lastActivityAt: new Date().toISOString(),
                viewCount: 1,
                replyCount: 0,
                upvotes: 0,
                downvotes: 0,
                isPinned: false,
                isLocked: false,
                isSolved: false,
                replies: [],
            };
            state.topics = [created, ...state.topics];
            state.rootComments[created.id] = [];
            return fulfillJson(route, wrap(created), 201);
        }

        const forumTopicMatch = path.match(/^\/api\/forum\/([^/]+)$/);
        if (forumTopicMatch && method === 'GET') {
            const topicId = forumTopicMatch[1];
            const topic = state.topics.find(t => t.id === topicId);
            if (!topic) {
                return fulfillJson(route, { success: false, statusCode: 404 }, 404);
            }
            return fulfillJson(route, wrap(topic));
        }

        const forumToggleMatch = path.match(/^\/api\/forum\/([^/]+)\/(follow|bookmark)$/);
        if (forumToggleMatch && method === 'PUT') {
            const [, topicId, action] = forumToggleMatch;
            const topic = state.topics.find(t => t.id === topicId) as (typeof state.topics)[number] & {
                following?: boolean;
                bookmarked?: boolean;
            };
            if (!topic) {
                return fulfillJson(route, { success: false, statusCode: 404 }, 404);
            }
            if (action === 'follow') {
                topic.following = !topic.following;
            } else {
                topic.bookmarked = !topic.bookmarked;
            }
            return fulfillJson(
                route,
                wrap({
                    topicId,
                    following: Boolean(topic.following),
                    bookmarked: Boolean(topic.bookmarked),
                }),
            );
        }

        const targetCommentsMatch = path.match(/^\/api\/comments\/target\/([^/]+)\/([^/]+)$/);
        if (targetCommentsMatch && method === 'GET') {
            const [, , targetId] = targetCommentsMatch;
            return fulfillJson(route, wrapPage(state.rootComments[targetId] ?? []));
        }

        const commentRepliesMatch = path.match(/^\/api\/comments\/([^/]+)\/replies$/);
        if (commentRepliesMatch && method === 'GET') {
            const [, commentId] = commentRepliesMatch;
            return fulfillJson(route, wrapPage(state.childComments[commentId] ?? []));
        }

        if (path === '/api/comments' && method === 'POST') {
            const body = (req.postDataJSON() ?? {}) as {
                targetType?: string;
                targetId?: string;
                textContent?: string;
                parentCommentId?: string | null;
            };
            const created: MockCommentDto = {
                id: `comment-${Date.now()}`,
                targetType: body.targetType ?? 'FORUM_TOPIC',
                targetId: body.targetId ?? 'topic-42',
                parentCommentId: body.parentCommentId ?? null,
                userId: state.user.userId,
                userName: state.user.name,
                userPhoto: '',
                isHighlighted: false,
                edited: false,
                createdAt: new Date().toISOString(),
                updatedAt: new Date().toISOString(),
                textContent: body.textContent ?? '',
                imageContent: null,
                upvotes: 0,
                downvotes: 0,
                replyCount: 0,
            };
            if (created.parentCommentId) {
                const existing = state.childComments[created.parentCommentId] ?? [];
                state.childComments[created.parentCommentId] = [...existing, created];
            } else {
                const existing = state.rootComments[created.targetId] ?? [];
                state.rootComments[created.targetId] = [...existing, created];
            }
            return fulfillJson(route, wrap(created), 201);
        }

        if (path === '/api/comments/user-votes' && method === 'GET') {
            return fulfillJson(route, wrap({}));
        }

        if (path.startsWith('/api/comments/title/')) {
            return fulfillJson(route, wrapPage([]));
        }

        // --- Background / Auxiliary endpoints ---
        if (path === '/api/behavior-events/config') {
            return fulfillJson(
                route,
                wrap({
                    enabled: false,
                    titleViewSeconds: 15,
                    bounceMinSeconds: 2,
                    chapterStartSeconds: 10,
                    chapterCompletionPercent: 90,
                    maxBatchSize: 100,
                }),
            );
        }
        if (path === '/api/behavior-events/batch') {
            return fulfillJson(route, wrap({ acceptedEventIds: [] }), 202);
        }
        if (path === '/api/trending') {
            return fulfillJson(route, wrap([]));
        }
        if (path === '/api/releases') {
            return fulfillJson(
                route,
                wrap({
                    releases: { content: [], page: 0, size: 30, totalElements: 0, totalPages: 0, last: true },
                    availableLanguages: ['pt-BR'],
                }),
            );
        }
        if (path === '/api/events' || path === '/api/news') {
            return fulfillJson(route, wrapPage([]));
        }
        if (path.startsWith('/api/users/me/reading-progress')) {
            return fulfillJson(route, wrap(null));
        }
        if (path === '/api/users/me/history' || path === '/api/error-logs') {
            return route.fulfill({ status: 204 });
        }

        return fulfillJson(route, wrapPage([]));
    });

    return {
        state,
        seedSessionInStorage: async () => {
            state.authenticated = true;
            await page.evaluate(user => {
                window.localStorage.setItem('toonlira:auth-user', JSON.stringify(user));
            }, state.user);
        },
    };
}
