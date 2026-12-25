import { useTranslation } from 'react-i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';

import { showSuccessToast } from '@shared/service/util/toastService';

import { updateProfile } from '../../../api/userService';
import useDebouncedCallback from '../../../lib/useDebouncedCallback';
import { profileSocialSchema, type ProfileSocialFormValues } from '../../../model/profileEditSchemas';
import type { EnrichedProfile } from '../../../model/user.types';
import { PEField, peInputBare, peIntro } from './peShared';

const AUTOSAVE_MS = 1000;

const FIELDS: { key: keyof ProfileSocialFormValues; label: string; prefix: string; placeholder: string }[] = [
    { key: 'twitter', label: 'Twitter / X', prefix: '@', placeholder: 'usuario' },
    { key: 'instagram', label: 'Instagram', prefix: '@', placeholder: 'usuario' },
    { key: 'myanimelist', label: 'MyAnimeList', prefix: 'myanimelist.net/profile/', placeholder: 'usuario' },
    { key: 'github', label: 'GitHub', prefix: 'github.com/', placeholder: 'usuario' },
];

const stripPrefix = (url: string, prefix: string) => (url.startsWith(prefix) ? url.slice(prefix.length) : url);

const buildInitialValues = (profile: EnrichedProfile): ProfileSocialFormValues => {
    const initial: ProfileSocialFormValues = {
        twitter: '',
        instagram: '',
        myanimelist: '',
        github: '',
    };
    for (const { key, prefix } of FIELDS) {
        const link = profile.socialLinks.find(sl => sl.platform === key);
        initial[key] = link ? stripPrefix(link.url, prefix) : '';
    }
    return initial;
};

type Props = { profile: EnrichedProfile; onSaved: () => void };

const RedesTab = ({ profile, onSaved }: Props) => {
    const { t } = useTranslation('user');

    const { watch, setValue, getValues } = useForm<ProfileSocialFormValues>({
        resolver: zodResolver(profileSocialSchema),
        mode: 'onChange',
        defaultValues: buildInitialValues(profile),
    });

    const handles = watch();

    const save = useDebouncedCallback(async (next: ProfileSocialFormValues) => {
        const parsed = profileSocialSchema.safeParse(next);
        if (!parsed.success) return;

        const socialLinks = FIELDS.filter(f => parsed.data[f.key]?.trim()).map(f => ({
            platform: f.key,
            url: `${f.prefix}${parsed.data[f.key].trim()}`,
        }));
        try {
            await updateProfile({ socialLinks });
            showSuccessToast(t('profile.edit.saved'));
            onSaved();
        } catch {
            // Toast de erro já disparado pelo interceptor Axios (httpInterceptors.ts).
        }
    }, AUTOSAVE_MS);

    const onChange = (key: keyof ProfileSocialFormValues, value: string) => {
        setValue(key, value, { shouldDirty: true, shouldValidate: true });
        save({ ...getValues(), [key]: value });
    };

    return (
        <div>
            <p className={peIntro}>{t('profile.edit.social.intro')}</p>
            {FIELDS.map(f => (
                <PEField key={f.key} label={f.label}>
                    <div className="flex h-10 items-center rounded-ui-xs border border-ui-gray-700 bg-ui-secondary">
                        <span className="flex h-full items-center border-r border-ui-gray-700 px-2.5 text-ui-small tracking-mr text-ui-tertiary">
                            {f.prefix}
                        </span>
                        <input
                            value={handles[f.key] || ''}
                            placeholder={f.placeholder}
                            maxLength={80}
                            onChange={e => onChange(f.key, e.target.value)}
                            className={peInputBare}
                        />
                    </div>
                </PEField>
            ))}
        </div>
    );
};

export default RedesTab;
