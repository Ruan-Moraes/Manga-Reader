import { useCallback, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';

import { ROUTES } from '@shared/constant/ROUTES';
import { withWebBasePath } from '@shared/constant/WEB_BASE_URL';
import { showErrorToast, showSuccessToast } from '@shared/service/util/toastService';

import { resetPassword } from '../api/authService';
import { buildResetPasswordSchema, type ResetPasswordValues } from './authPasswordSchemas';

const useResetPassword = () => {
    const { t } = useTranslation('auth');
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();

    const token = searchParams.get('token') ?? '';
    const [isLoading, setIsLoading] = useState(false);

    const schema = useMemo(() => buildResetPasswordSchema(t), [t]);

    const {
        watch,
        setValue,
        clearErrors,
        handleSubmit: rhfHandleSubmit,
        formState: { errors: formErrors },
    } = useForm<ResetPasswordValues>({
        resolver: zodResolver(schema),
        defaultValues: {
            password: '',
            confirmPassword: '',
        },
    });

    const password = watch('password');
    const confirmPassword = watch('confirmPassword');

    const handlePasswordChange = useCallback(
        (e: React.ChangeEvent<HTMLInputElement>) => {
            setValue('password', e.target.value, { shouldDirty: true });
            clearErrors('password');
        },
        [clearErrors, setValue],
    );

    const handleConfirmPasswordChange = useCallback(
        (e: React.ChangeEvent<HTMLInputElement>) => {
            setValue('confirmPassword', e.target.value, { shouldDirty: true });
            clearErrors('confirmPassword');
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
                        const message = await resetPassword(token, values.password);
                        showSuccessToast(message ?? t('resetPassword.success'));
                        navigate(withWebBasePath(ROUTES.LOGIN));
                    } catch {
                        // Toast de erro já disparado pelo interceptor Axios (httpInterceptors.ts).
                    } finally {
                        setIsLoading(false);
                    }
                },
                () => {
                    showErrorToast(t('validation.fixErrors'), {
                        toastId: 'reset-password-validation',
                    });
                },
            )(e);
        },
        [navigate, rhfHandleSubmit, t, token],
    );

    return {
        token,
        password,
        confirmPassword,
        isLoading,
        errors: {
            password: formErrors.password?.message,
            confirmPassword: formErrors.confirmPassword?.message,
        },
        handlePasswordChange,
        handleConfirmPasswordChange,
        handleSubmit,
    };
};

export default useResetPassword;
