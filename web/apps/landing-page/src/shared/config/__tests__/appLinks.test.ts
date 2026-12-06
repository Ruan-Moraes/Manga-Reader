import { expect, it, vi } from 'vitest';

import { APP_LINKS } from '../appLinks';

it('links to the application site for terms, privacy, and cookies', () => {
    expect(APP_LINKS.terms).toBe('https://toonlira-rm.web.app/legal/terms');
    expect(APP_LINKS.privacy).toBe('https://toonlira-rm.web.app/legal/privacy');
    expect(APP_LINKS.cookies).toBe('https://toonlira-rm.web.app/legal/privacy#cookies');
});

it('uses HTTPS links from the official store domains', async () => {
    vi.stubEnv('VITE_APP_STORE_URL', 'https://apps.apple.com/app/id123');
    vi.stubEnv('VITE_GOOGLE_PLAY_URL', 'http://play.google.com/store/apps/details?id=test');
    vi.resetModules();

    try {
        const { APP_STORE_LINKS } = await import('../appLinks');
        expect(APP_STORE_LINKS.apple).toBe('https://apps.apple.com/app/id123');
        expect(APP_STORE_LINKS.play).toBeUndefined();
    } finally {
        vi.unstubAllEnvs();
        vi.resetModules();
    }
});
