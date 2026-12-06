import { expect, it } from 'vitest';

import i18n, { i18nReady } from '../config';

it('loads each supported catalog when the user switches language', async () => {
    await i18nReady;

    try {
        await i18n.changeLanguage('en-US');
        expect(i18n.t('composer.cancel')).toBe('Cancel');
        expect(i18n.hasResourceBundle('en-US', 'admin')).toBe(true);

        await i18n.changeLanguage('es-ES');
        expect(i18n.t('composer.cancel')).toBe('Cancelar');
        expect(i18n.hasResourceBundle('es-ES', 'admin')).toBe(true);
    } finally {
        await i18n.changeLanguage('pt-BR');
    }
});
