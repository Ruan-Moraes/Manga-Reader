import { z } from 'zod';

export const BIO_MAX = 280;

export const profileInfoSchema = z.object({
    name: z.string().trim().min(1).max(100),
    handle: z
        .string()
        .max(30)
        .refine(val => val.length === 0 || /^[a-z0-9_]{3,30}$/.test(val)),
    bio: z.string().max(BIO_MAX),
    photoUrl: z.string(),
});

export type ProfileInfoFormValues = z.infer<typeof profileInfoSchema>;

export const profileSocialSchema = z.object({
    twitter: z.string().max(80),
    instagram: z.string().max(80),
    myanimelist: z.string().max(80),
    github: z.string().max(80),
});

export type ProfileSocialFormValues = z.infer<typeof profileSocialSchema>;
