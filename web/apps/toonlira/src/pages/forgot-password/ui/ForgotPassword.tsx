import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';

import { requestPasswordReset, AuthShell, AuthField, AuthSubmit } from '@features/auth';
import { withWebBasePath } from '@shared/constant/WEB_BASE_URL';
import { ROUTES } from '@shared/constant/ROUTES';

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const ForgotPassword = () => {
    const navigate = useNavigate();
    const { t } = useTranslation('auth');

    const [sent, setSent] = useState(false);
    const [expirationMinutes, setExpirationMinutes] = useState<number | null>(null);

    const schema = useMemo(
        () =>
            z.object({
                email: z
                    .string()
                    .trim()
                    .refine(val => EMAIL_RE.test(val), { message: t('forgotPassword.emailValidation') }),
            }),
        [t],
    );

    const {
        watch,
        setValue,
        clearErrors,
        handleSubmit,
        formState: { errors, isSubmitting },
    } = useForm<{ email: string }>({
        resolver: zodResolver(schema),
        defaultValues: { email: '' },
    });

    const email = watch('email');

    const onSubmit = async (values: { email: string }) => {
        try {
            const result = await requestPasswordReset(values.email.trim());
            setExpirationMinutes(
                result.expiresInSeconds === null ? null : Math.max(1, Math.ceil(result.expiresInSeconds / 60)),
            );
        } catch {
            // Nunca revela se o e-mail está cadastrado ou não.
            setExpirationMinutes(null);
        } finally {
            setSent(true);
        }
    };

    const go = (path: string) => (e: React.MouseEvent) => {
        e.preventDefault();
        navigate(path);
    };

    if (sent) {
        return (
            <AuthShell
                eyebrow={t('forgotPassword.sentEyebrow')}
                title={t('forgotPassword.sentTitle')}
                subtitle={t('forgotPassword.sentSubtitle')}
                footer={
                    <>
                        {t('forgotPassword.sentNotReceived')}{' '}
                        <a
                            href="#"
                            onClick={e => {
                                e.preventDefault();
                                setSent(false);
                            }}
                            className="font-ui-bold tracking-mr text-ui-accent-fg no-underline"
                        >
                            {t('forgotPassword.sentTryAgain')}
                        </a>
                        {' · '}
                        <a
                            href={withWebBasePath(ROUTES.LOGIN)}
                            onClick={go(withWebBasePath(ROUTES.LOGIN))}
                            className="font-ui-bold tracking-mr text-ui-accent-fg no-underline"
                        >
                            {t('forgotPassword.backToLoginLink')}
                        </a>
                    </>
                }
            >
                <div className="flex items-start gap-3.5 rounded-ui-sm border border-ui-success bg-ui-success-surface p-5">
                    <div
                        className="flex size-9 shrink-0 items-center justify-center rounded-ui-xs text-[18px] text-ui-success"
                        aria-hidden
                    >
                        ✓
                    </div>
                    <div className="min-w-0 flex-1">
                        <div className="mb-1 text-[13px] font-ui-bold tracking-mr text-ui-fg">
                            {t('forgotPassword.sentLinkSentTo')} <span className="text-ui-accent-fg">{email}</span>
                        </div>
                        <div className="text-ui-small leading-relaxed text-ui-gray-200">
                            {expirationMinutes === null
                                ? t('forgotPassword.sentExpiryUnknown')
                                : t('forgotPassword.sentExpiry', { minutes: expirationMinutes })}
                        </div>
                    </div>
                </div>

                <div className="mt-4">
                    <div className="mb-2 text-ui-tiny font-ui-extrabold uppercase tracking-[0.12em] text-ui-accent-fg">
                        {t('forgotPassword.sentNextSteps')}
                    </div>
                    <ol className="m-0 list-decimal pl-5 text-[13px] leading-[1.7] text-ui-gray-200">
                        <li>{t('forgotPassword.sentStep1')}</li>
                        <li>{t('forgotPassword.sentStep2')}</li>
                        <li>{t('forgotPassword.sentStep3')}</li>
                    </ol>
                </div>
            </AuthShell>
        );
    }

    return (
        <AuthShell
            eyebrow={t('forgotPassword.eyebrow')}
            title={t('forgotPassword.title')}
            subtitle={t('forgotPassword.subtitle')}
            footer={
                <>
                    {t('forgotPassword.remembered')}{' '}
                    <a
                        href={withWebBasePath(ROUTES.LOGIN)}
                        onClick={go(withWebBasePath(ROUTES.LOGIN))}
                        className="font-ui-bold tracking-mr text-ui-accent-fg no-underline"
                    >
                        {t('forgotPassword.backToLoginLink')}
                    </a>
                </>
            }
        >
            <form onSubmit={e => void handleSubmit(onSubmit)(e)} noValidate aria-label={t('forgotPassword.formAria')}>
                <AuthField
                    label={t('forgotPassword.emailLabel')}
                    type="email"
                    autoComplete="email"
                    value={email}
                    onChange={e => {
                        setValue('email', e.target.value, { shouldDirty: true });
                        clearErrors('email');
                    }}
                    placeholder={t('forgotPassword.emailPlaceholder')}
                    hint={t('forgotPassword.emailHint')}
                    error={errors.email?.message}
                />
                <AuthSubmit loading={isSubmitting}>{t('forgotPassword.submitAction')}</AuthSubmit>
            </form>
        </AuthShell>
    );
};

export default ForgotPassword;
