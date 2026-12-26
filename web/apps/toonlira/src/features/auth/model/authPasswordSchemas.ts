import { z } from 'zod';
import type { TFunction } from 'i18next';

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export const buildForgotPasswordPageSchema = (t: TFunction<'auth'>) =>
    z.object({
        email: z
            .string()
            .trim()
            .refine(value => EMAIL_RE.test(value), {
                message: t('forgotPassword.emailValidation'),
            }),
    });

export type ForgotPasswordPageValues = z.infer<ReturnType<typeof buildForgotPasswordPageSchema>>;

export const buildForgotPasswordSchema = (t: TFunction<'auth'>) =>
    z.object({
        email: z
            .string()
            .trim()
            .min(1, t('validation.emailRequired'))
            .refine(value => EMAIL_RE.test(value), {
                message: t('validation.emailInvalid'),
            }),
    });

export type ForgotPasswordValues = z.infer<ReturnType<typeof buildForgotPasswordSchema>>;

export const buildResetPasswordSchema = (t: TFunction<'auth'>) =>
    z
        .object({
            password: z
                .string()
                .min(1, t('validation.passwordRequired'))
                .min(6, t('validation.passwordMin')),
            confirmPassword: z.string().min(1, t('validation.confirmPasswordRequired')),
        })
        .refine(values => values.password === values.confirmPassword, {
            path: ['confirmPassword'],
            message: t('validation.passwordsDoNotMatch'),
        });

export type ResetPasswordValues = z.infer<ReturnType<typeof buildResetPasswordSchema>>;
