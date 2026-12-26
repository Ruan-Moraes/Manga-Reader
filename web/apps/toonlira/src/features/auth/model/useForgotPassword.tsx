import { useCallback, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';

import { showErrorToast, showSuccessToast } from '@shared/service/util/toastService';

import { requestPasswordReset } from '../api/authService';
import { buildForgotPasswordSchema, type ForgotPasswordValues } from './authPasswordSchemas';

const useForgotPassword = () => {
    const { t } = useTranslation('auth');
    const [isLoading, setIsLoading] = useState(false);
    const [isSubmitted, setIsSubmitted] = useState(false);

    const schema = useMemo(() => buildForgotPasswordSchema(t), [t]);

    const {
        watch,
        setValue,
        clearErrors,
        handleSubmit: rhfHandleSubmit,
        formState: { errors: formErrors },
    } = useForm<ForgotPasswordValues>({
        resolver: zodResolver(schema),
        defaultValues: { email: '' },
    });

    const email = watch('email');

    const handleEmailChange = useCallback(
        (e: React.ChangeEvent<HTMLInputElement>) => {
            setValue('email', e.target.value, { shouldDirty: true });
            clearErrors('email');
        },
        [clearErrors, setValue],
    );

    const handleSubmit = useCallback(
        async (e: React.FormEvent<HTMLFormElement>) => {
            e.preventDefault();

            await rhfHandleSubmit(
                async values => {
                    setIsLoading(true);
                    try {
                        const result = await requestPasswordReset(values.email.trim());
                        setIsSubmitted(true);
                        showSuccessToast(result.message ?? t('forgotPassword.success'));
                    } catch {
                        // Toast de erro já disparado pelo interceptor Axios (httpInterceptors.ts).
                    } finally {
                        setIsLoading(false);
                    }
                },
                () => {
                    showErrorToast(t('validation.fixErrors'), {
                        toastId: 'forgot-password-validation',
                    });
                },
            )(e);
        },
        [rhfHandleSubmit, t],
    );

    return {
        email,
        isLoading,
        isSubmitted,
        errors: {
            email: formErrors.email?.message,
        },
        handleEmailChange,
        handleSubmit,
    };
};

export default useForgotPassword;
