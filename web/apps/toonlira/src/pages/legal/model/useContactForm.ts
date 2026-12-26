import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';

const SUBMIT_DELAY_MS = 1000;

export type ContactStatus = 'idle' | 'submitting' | 'sent';

type ContactFormValues = { name: string; email: string; topic: string; message: string };

type FieldEvent = React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>;

export default function useContactForm() {
    const { t } = useTranslation('legal');
    const [status, setStatus] = useState<ContactStatus>('idle');

    const schema = useMemo(
        () =>
            z.object({
                name: z.string().trim().min(1, t('contact.form.errors.nameRequired')),
                email: z
                    .string()
                    .trim()
                    .min(1, t('contact.form.errors.emailRequired'))
                    .refine(v => /\S+@\S+\.\S+/.test(v), { message: t('contact.form.errors.emailInvalid') }),
                topic: z.string().min(1, t('contact.form.errors.topicRequired')),
                message: z
                    .string()
                    .trim()
                    .min(1, t('contact.form.errors.messageRequired'))
                    .min(10, t('contact.form.errors.messageTooShort')),
            }),
        [t],
    );

    const {
        watch,
        setValue,
        clearErrors,
        reset: resetForm,
        handleSubmit: rhfHandleSubmit,
        formState: { errors: formErrors },
    } = useForm<ContactFormValues>({
        resolver: zodResolver(schema),
        defaultValues: { name: '', email: '', topic: '', message: '' },
    });

    const form = watch();

    const set = (key: keyof ContactFormValues) => (e: FieldEvent) => {
        setValue(key, e.target.value, { shouldDirty: true });
        clearErrors(key);
    };

    const errors: Partial<Record<keyof ContactFormValues, string>> = {
        ...(formErrors.name?.message ? { name: formErrors.name.message } : {}),
        ...(formErrors.email?.message ? { email: formErrors.email.message } : {}),
        ...(formErrors.topic?.message ? { topic: formErrors.topic.message } : {}),
        ...(formErrors.message?.message ? { message: formErrors.message.message } : {}),
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        await rhfHandleSubmit(async () => {
            setStatus('submitting');
            await new Promise(r => setTimeout(r, SUBMIT_DELAY_MS));
            setStatus('sent');
        })(e);
    };

    const reset = () => {
        resetForm({ name: '', email: '', topic: '', message: '' });
        clearErrors();
        setStatus('idle');
    };

    return { form, errors, status, set, handleSubmit, reset };
}
