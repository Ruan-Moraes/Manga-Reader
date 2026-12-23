import { z } from 'zod';
import type { TFunction } from 'i18next';

export const buildForumComposerSchema = (t: TFunction<'forum'>) =>
    z.object({
        category: z.string().trim().min(1, t('composer.validation.categoryRequired')),
        title: z
            .string()
            .trim()
            .min(10, t('composer.validation.titleLength'))
            .max(120, t('composer.validation.titleLength')),
        body: z
            .string()
            .trim()
            .min(30, t('composer.validation.contentLength'))
            .max(10_000, t('composer.validation.contentLength')),
        tags: z.array(z.string()),
    });

export type ForumComposerFormValues = z.infer<ReturnType<typeof buildForumComposerSchema>>;
