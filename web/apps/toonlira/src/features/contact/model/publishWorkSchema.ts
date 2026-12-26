import { z } from 'zod';

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const URL_REGEX = /^https?:\/\/.+/;

export const buildPublishWorkSchema = (t: (key: string) => string) =>
    z.object({
        name: z
            .string()
            .trim()
            .min(1, t('form.errors.nameRequired'))
            .min(2, t('form.errors.nameMin')),
        email: z
            .string()
            .trim()
            .min(1, t('form.errors.emailRequired'))
            .refine(v => EMAIL_REGEX.test(v), { message: t('form.errors.emailInvalid') }),
        workType: z.string().min(1, t('form.errors.workTypeRequired')),
        workTitle: z
            .string()
            .trim()
            .min(1, t('form.errors.workTitleRequired'))
            .min(2, t('form.errors.workTitleMin')),
        synopsis: z
            .string()
            .trim()
            .min(1, t('form.errors.synopsisRequired'))
            .min(10, t('form.errors.synopsisMin'))
            .max(2000, t('form.errors.synopsisMax')),
        portfolioLink: z
            .string()
            .trim()
            .refine(v => v.length === 0 || URL_REGEX.test(v), {
                message: t('form.errors.portfolioLinkInvalid'),
            }),
        message: z
            .string()
            .trim()
            .min(1, t('form.errors.messageRequired'))
            .min(10, t('form.errors.messageMin'))
            .max(5000, t('form.errors.messageMax')),
    });

export type PublishWorkFormValues = z.infer<ReturnType<typeof buildPublishWorkSchema>>;
