import { z } from 'zod';

import { DEFAULT_LANGUAGE, type LocalizedString } from '@shared/type/i18n';

const localizedRecordSchema = z.custom<LocalizedString>(val => typeof val === 'object' && val !== null);

export const buildEventFormSchema = (t: (key: string, fallback?: string) => string) =>
    z
        .object({
            title: localizedRecordSchema.refine(val => ((val?.[DEFAULT_LANGUAGE] ?? '').trim().length >= 1), {
                message: t('eventForm.errors.titleRequired', 'O título em português é obrigatório.'),
            }),
            subtitle: localizedRecordSchema,
            description: localizedRecordSchema,
            startDate: z.string().min(1, t('eventForm.errors.startDateRequired', 'Informe a data de início.')),
            endDate: z.string().min(1, t('eventForm.errors.endDateRequired', 'Informe a data de término.')),
            timeline: z.string().min(1),
            status: z.string().min(1),
            type: z.string().min(1),
            image: z.string(),
            locationLabel: z.string(),
            locationCity: z.string(),
            locationIsOnline: z.boolean(),
            organizerName: z.string(),
            priceLabel: z.string(),
            isFeatured: z.boolean(),
        })
        .refine(
            values => {
                if (!values.startDate || !values.endDate) return true;
                return values.endDate >= values.startDate;
            },
            {
                path: ['endDate'],
                message: t('eventForm.errors.endBeforeStart', 'A data de término deve ser igual ou posterior ao início.'),
            },
        );

export type EventFormValues = z.infer<ReturnType<typeof buildEventFormSchema>>;
