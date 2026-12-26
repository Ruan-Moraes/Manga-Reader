import { useCallback, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQueryClient } from '@tanstack/react-query';

import { showSuccessToast } from '@shared/service/util/toastService';
import { QUERY_KEYS } from '@shared/constant/QUERY_KEYS';

import { banUser, changeUserRole, changeUserVerified, deleteUser, unbanUser } from '../api/adminUserService';
import type { BanUserRequest } from '../model/admin.types';

const useAdminUserActions = () => {
    const { t } = useTranslation('admin');
    const queryClient = useQueryClient();
    const [isSubmitting, setIsSubmitting] = useState(false);

    const invalidateUsers = useCallback(() => {
        queryClient.invalidateQueries({
            queryKey: [QUERY_KEYS.ADMIN_USERS],
        });
        queryClient.invalidateQueries({
            queryKey: [QUERY_KEYS.ADMIN_USER_DETAIL],
        });
        queryClient.invalidateQueries({
            queryKey: [QUERY_KEYS.ADMIN_DASHBOARD_METRICS],
        });
    }, [queryClient]);

    const handleChangeRole = useCallback(
        async (userId: string, role: string) => {
            setIsSubmitting(true);
            try {
                await changeUserRole(userId, { role });
                showSuccessToast('Role alterado com sucesso.');
                invalidateUsers();
            } catch {
                // Toast de erro já disparado pelo interceptor Axios.
            } finally {
                setIsSubmitting(false);
            }
        },
        [invalidateUsers],
    );

    const handleToggleVerified = useCallback(
        async (userId: string, verified: boolean) => {
            setIsSubmitting(true);
            try {
                await changeUserVerified(userId, { verified });
                showSuccessToast(verified ? t('userDetail.verifiedSuccess') : t('userDetail.unverifiedSuccess'));
                invalidateUsers();
            } catch {
                // Toast de erro já disparado pelo interceptor Axios.
            } finally {
                setIsSubmitting(false);
            }
        },
        [invalidateUsers, t],
    );

    const handleBan = useCallback(
        async (userId: string, data: BanUserRequest) => {
            setIsSubmitting(true);
            try {
                await banUser(userId, data);
                showSuccessToast('Usuário banido com sucesso.');
                invalidateUsers();
            } catch {
                // Toast de erro já disparado pelo interceptor Axios.
            } finally {
                setIsSubmitting(false);
            }
        },
        [invalidateUsers],
    );

    const handleUnban = useCallback(
        async (userId: string) => {
            setIsSubmitting(true);
            try {
                await unbanUser(userId);
                showSuccessToast('Ban removido com sucesso.');
                invalidateUsers();
            } catch {
                // Toast de erro já disparado pelo interceptor Axios.
            } finally {
                setIsSubmitting(false);
            }
        },
        [invalidateUsers],
    );

    const handleDelete = useCallback(
        async (userId: string) => {
            setIsSubmitting(true);
            try {
                await deleteUser(userId);
                showSuccessToast('Usuário removido com sucesso.');
                invalidateUsers();
            } catch {
                // Toast de erro já disparado pelo interceptor Axios.
            } finally {
                setIsSubmitting(false);
            }
        },
        [invalidateUsers],
    );

    return {
        isSubmitting,
        handleChangeRole,
        handleToggleVerified,
        handleBan,
        handleUnban,
        handleDelete,
    };
};

export default useAdminUserActions;
