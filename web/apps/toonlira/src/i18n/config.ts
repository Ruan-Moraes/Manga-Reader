import { initReactI18next } from 'react-i18next';
import i18n, { type BackendModule } from 'i18next';
import LanguageDetector from 'i18next-browser-languagedetector';
import { brand } from '@/shared/config/brand.generated';

import portuguese from './locales/pt-BR';

export const SUPPORTED_LANGUAGES = ['pt-BR', 'en-US', 'es-ES'] as const;
export const DEFAULT_LANGUAGE = 'pt-BR';

export const NAMESPACES = [
    'common',
    'home',
    'layout',
    'auth',
    'user',
    'manga',
    'comment',
    'news',
    'category',
    'rating',
    'forum',
    'group',
    'event',
    'admin',
    'contact',
    'library',
    'store',
    'help',
    'legal',
] as const;

const catalogs = {
    'en-US': () => import('./locales/en-US'),
    'es-ES': () => import('./locales/es-ES'),
};

const catalogBackend: BackendModule = {
    type: 'backend',
    init() {},
    read(language, namespace, callback) {
        if (!(namespace in portuguese) || !(language in catalogs)) {
            callback(null, {});
            return;
        }
        const loadCatalog = catalogs[language as keyof typeof catalogs];
        void loadCatalog().then(
            ({ default: catalog }) => callback(null, catalog[namespace as keyof typeof portuguese]),
            (error: Error) => callback(error, false),
        );
    },
};

export const i18nReady = i18n.use(LanguageDetector)
    .use(catalogBackend)
    .use(initReactI18next)
    .init({
        resources: { 'pt-BR': portuguese },
        partialBundledLanguages: true,
        load: 'currentOnly',
        fallbackLng: DEFAULT_LANGUAGE,
        supportedLngs: SUPPORTED_LANGUAGES,
        defaultNS: 'common',
        ns: NAMESPACES,
        interpolation: {
            escapeValue: false,
            defaultVariables: { brandName: brand.name },
        },
        detection: {
            order: ['localStorage', 'navigator'],
            caches: ['localStorage'],
            lookupLocalStorage: 'i18nextLng',
        },
    });

export default i18n;
