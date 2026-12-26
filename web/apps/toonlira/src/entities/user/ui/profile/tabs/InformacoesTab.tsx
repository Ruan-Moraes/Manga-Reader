import { useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Plus } from 'lucide-react';

import { Avatar } from '@ui/Avatar';
import { uploadMedia } from '@shared/service/mediaService';
import { showErrorToast, showSuccessToast } from '@shared/service/util/toastService';

import { updateProfile, type UpdateProfilePayload } from '../../../api/userService';
import useDebouncedCallback from '../../../lib/useDebouncedCallback';
import { BIO_MAX, profileInfoSchema, type ProfileInfoFormValues } from '../../../model/profileEditSchemas';
import type { EnrichedProfile } from '../../../model/user.types';
import { FavoriteGenresField } from './FavoriteGenresField';
import { PEField, peInput, peSmallBtn } from './peShared';

const AUTOSAVE_MS = 1000;

type Props = { profile: EnrichedProfile; onSaved: () => void };

const InformacoesTab = ({ profile, onSaved }: Props) => {
    const { t } = useTranslation('user');
    const fileInputRef = useRef<HTMLInputElement>(null);
    const [isUploadingAvatar, setIsUploadingAvatar] = useState(false);

    const { watch, setValue } = useForm<ProfileInfoFormValues>({
        resolver: zodResolver(profileInfoSchema),
        mode: 'onChange',
        defaultValues: {
            name: profile.name ?? '',
            handle: profile.username ?? (profile.name ?? '').toLowerCase().replace(/\s+/g, '_'),
            bio: profile.bio ?? '',
            photoUrl: profile.photoUrl ?? '',
        },
    });

    const name = watch('name');
    const handle = watch('handle');
    const bio = watch('bio');
    const photoUrl = watch('photoUrl');

    const save = useDebouncedCallback(async (payload: UpdateProfilePayload) => {
        try {
            await updateProfile(payload);
            showSuccessToast(t('profile.edit.saved'));
            onSaved();
        } catch {
            // Toast de erro já disparado pelo interceptor Axios (httpInterceptors.ts).
        }
    }, AUTOSAVE_MS);

    const saveUsername = useDebouncedCallback(async (value: string) => {
        try {
            await updateProfile({ username: value });
            showSuccessToast(t('profile.edit.saved'));
            onSaved();
        } catch {
            // Toast de erro já disparado pelo interceptor Axios (httpInterceptors.ts).
        }
    }, AUTOSAVE_MS);

    const savePhoto = async (url: string) => {
        setValue('photoUrl', url, { shouldDirty: true, shouldValidate: true });
        try {
            await updateProfile({ photoUrl: url });
            showSuccessToast(t('profile.edit.saved'));
            onSaved();
        } catch {
            // Toast de erro já disparado pelo interceptor Axios (httpInterceptors.ts).
        }
    };

    const handleAvatarFile = async (file: File | undefined) => {
        if (!file || isUploadingAvatar) return;
        setIsUploadingAvatar(true);
        try {
            const uploaded = await uploadMedia(file, 'AVATAR');
            await savePhoto(uploaded.url);
        } catch {
            showErrorToast(t('profile.edit.info.photoUploadError', { defaultValue: 'Falha ao enviar avatar.' }));
        } finally {
            setIsUploadingAvatar(false);
        }
    };

    return (
        <div>
            <input
                ref={fileInputRef}
                type="file"
                accept="image/jpeg,image/png,image/webp,image/avif"
                hidden
                data-testid="avatar-upload-input"
                onChange={e => {
                    const file = e.target.files?.[0];
                    void handleAvatarFile(file);
                    e.target.value = '';
                }}
            />

            <div className="mb-[18px] flex items-center gap-3.5 rounded-ui-sm border border-ui-border bg-ui-surface-interactive p-3.5">
                <div className="relative">
                    <Avatar src={photoUrl || undefined} name={name} size={64} />
                    <button
                        type="button"
                        aria-label={t('profile.edit.info.photoLabel')}
                        disabled={isUploadingAvatar}
                        onClick={() => fileInputRef.current?.click()}
                        className="ui-focus-ring absolute -bottom-1 -right-1 flex size-6 cursor-pointer items-center justify-center rounded-ui-xs border-2 border-ui-primary bg-ui-accent p-0 text-ui-on-accent"
                    >
                        <Plus size={12} />
                    </button>
                </div>
                <div className="min-w-0 flex-1">
                    <div className="mb-1 text-[13px] font-ui-bold tracking-mr text-ui-fg">
                        {t('profile.edit.info.photoLabel')}
                    </div>
                    <div className="text-ui-tiny leading-normal text-ui-gray-300">{t('profile.edit.info.photoHint')}</div>
                    <div className="mt-2 flex gap-1.5">
                        <button
                            type="button"
                            disabled={isUploadingAvatar}
                            className={peSmallBtn('ghost')}
                            onClick={() => fileInputRef.current?.click()}
                        >
                            {t('profile.edit.info.changePhoto')}
                        </button>
                        <button
                            type="button"
                            disabled={isUploadingAvatar}
                            className={peSmallBtn('danger')}
                            onClick={() => void savePhoto('')}
                        >
                            {t('profile.edit.info.removePhoto')}
                        </button>
                    </div>
                </div>
            </div>

            <PEField label={t('profile.edit.info.nameLabel')}>
                <input
                    value={name}
                    maxLength={100}
                    onChange={e => {
                        const next = e.target.value;
                        setValue('name', next, { shouldDirty: true, shouldValidate: true });
                        if (next.trim().length >= 1) {
                            save({ name: next });
                        }
                    }}
                    className={peInput}
                />
            </PEField>

            <PEField label={t('profile.edit.info.userLabel')} hint={t('profile.edit.info.userHint', { handle })}>
                <div className="flex h-10 items-center rounded-ui-xs border border-ui-gray-700 bg-ui-secondary">
                    <span className="whitespace-nowrap pl-2.5 text-[13px] tracking-mr text-ui-tertiary">mr.app/u/</span>
                    <input
                        value={handle}
                        maxLength={30}
                        onChange={e => {
                            const next = e.target.value.toLowerCase().replace(/[^a-z0-9_]/g, '').slice(0, 30);
                            setValue('handle', next, { shouldDirty: true, shouldValidate: true });
                            if (next.length >= 3) {
                                saveUsername(next);
                            }
                        }}
                        className="h-full w-full border-0 bg-transparent pl-0 pr-2.5 font-ui-sans text-[13px] tracking-mr text-ui-fg outline-none"
                    />
                </div>
            </PEField>

            <PEField label={t('profile.edit.info.bioLabel')} hint={t('profile.edit.info.bioHint', { count: bio.length, max: BIO_MAX })}>
                <textarea
                    value={bio}
                    rows={4}
                    onChange={e => {
                        const next = e.target.value.slice(0, BIO_MAX);
                        setValue('bio', next, { shouldDirty: true, shouldValidate: true });
                        save({ bio: next });
                    }}
                    className="box-border min-h-24 w-full resize-y rounded-ui-xs border border-ui-gray-700 bg-ui-secondary p-2.5 font-ui-sans text-[13px] leading-normal tracking-mr text-ui-fg outline-none"
                />
            </PEField>

            <FavoriteGenresField initialGenres={profile.favoriteGenres ?? []} onSaved={onSaved} />
        </div>
    );
};

export default InformacoesTab;
