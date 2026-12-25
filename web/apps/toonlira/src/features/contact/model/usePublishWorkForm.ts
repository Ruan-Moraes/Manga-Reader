import { type FormEvent, useCallback, useMemo, useState } from 'react';
import i18next from 'i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';

import { showErrorToast, showSuccessToast } from '@shared/service/util/toastService';
import { getStoredSession } from '@shared/service/session';

import { submitPublishWorkContact, type PublishWorkRequest } from '../api/contactService';
import { buildPublishWorkSchema, type PublishWorkFormValues } from './publishWorkSchema';

type FormErrors = Partial<Record<keyof PublishWorkFormValues, string>>;

const buildInitialDraft = (): PublishWorkFormValues => {
    const session = getStoredSession();

    return {
        name: session?.name ?? '',
        email: session?.email ?? '',
        workType: '',
        workTitle: '',
        synopsis: '',
        portfolioLink: '',
        message: '',
    };
};

const usePublishWorkForm = () => {
    const [isSubmitting, setIsSubmitting] = useState(false);

    const schema = useMemo(
        () => buildPublishWorkSchema((key: string) => i18next.t(key, { ns: 'contact' }) as string),
        [],
    );

    const {
        watch,
        setValue,
        clearErrors,
        reset,
        handleSubmit: rhfHandleSubmit,
        formState: { errors: formErrors },
    } = useForm<PublishWorkFormValues>({
        resolver: zodResolver(schema),
        reValidateMode: 'onSubmit',
        defaultValues: buildInitialDraft(),
    });

    const draft = watch();

    const updateField = useCallback(
        (field: keyof PublishWorkFormValues, value: string) => {
            setValue(field, value, { shouldDirty: true });
            clearErrors(field);
        },
        [clearErrors, setValue],
    );

    const errors: FormErrors = {
        ...(formErrors.name?.message ? { name: formErrors.name.message } : {}),
        ...(formErrors.email?.message ? { email: formErrors.email.message } : {}),
        ...(formErrors.workType?.message ? { workType: formErrors.workType.message } : {}),
        ...(formErrors.workTitle?.message ? { workTitle: formErrors.workTitle.message } : {}),
        ...(formErrors.synopsis?.message ? { synopsis: formErrors.synopsis.message } : {}),
        ...(formErrors.portfolioLink?.message ? { portfolioLink: formErrors.portfolioLink.message } : {}),
        ...(formErrors.message?.message ? { message: formErrors.message.message } : {}),
    };

    const handleSubmit = useCallback(
        async (event: FormEvent<HTMLFormElement>) => {
            event.preventDefault();

            await rhfHandleSubmit(
                async values => {
                    setIsSubmitting(true);
                    try {
                        const payload: PublishWorkRequest = {
                            name: values.name.trim(),
                            email: values.email.trim(),
                            workType: values.workType,
                            workTitle: values.workTitle.trim(),
                            synopsis: values.synopsis.trim(),
                            portfolioLink: values.portfolioLink.trim() || undefined,
                            message: values.message.trim(),
                        };

                        const responseMessage = await submitPublishWorkContact(payload);

                        showSuccessToast(responseMessage ?? i18next.t('form.toasts.success', { ns: 'contact' }), {
                            toastId: 'publish-work-success',
                        });

                        reset(buildInitialDraft());
                        clearErrors();
                    } finally {
                        setIsSubmitting(false);
                    }
                },
                () => {
                    showErrorToast(
                        i18next.t('form.toasts.validationFailed', {
                            ns: 'contact',
                        }),
                        {
                            toastId: 'publish-work-validation',
                        },
                    );
                },
            )(event);
        },
        [clearErrors, reset, rhfHandleSubmit],
    );

    return {
        draft,
        errors,
        isSubmitting,
        updateField,
        handleSubmit,
    };
};

export default usePublishWorkForm;
