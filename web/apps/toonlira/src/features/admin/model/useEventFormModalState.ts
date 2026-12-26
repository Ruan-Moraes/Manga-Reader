import { useEffect, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';

import { DEFAULT_LANGUAGE, type LocalizedString } from '@shared/type/i18n';

import type { AdminEvent, CreateEventRequest, UpdateEventRequest } from '../model/admin.types';
import { buildEventFormSchema, type EventFormValues } from './eventFormSchema';

const toDefaultValues = (event?: AdminEvent | null): EventFormValues => {
    if (event) {
        return {
            startDate: event.startDate.slice(0, 16),
            endDate: event.endDate.slice(0, 16),
            timeline: event.timeline,
            status: event.status,
            type: event.type,
            image: event.image ?? '',
            locationLabel: event.locationLabel ?? '',
            locationCity: event.locationCity ?? '',
            locationIsOnline: event.locationIsOnline,
            organizerName: event.organizerName ?? '',
            priceLabel: event.priceLabel ?? '',
            isFeatured: event.isFeatured,
            title: event.title ?? {},
            subtitle: event.subtitle ?? {},
            description: event.description ?? {},
        };
    }

    return {
        startDate: '',
        endDate: '',
        timeline: 'UPCOMING',
        status: 'COMING_SOON',
        type: 'online',
        image: '',
        locationLabel: '',
        locationCity: '',
        locationIsOnline: true,
        organizerName: '',
        priceLabel: '',
        isFeatured: false,
        title: {},
        subtitle: {},
        description: {},
    };
};

const useEventFormModalState = (
    event: AdminEvent | null | undefined,
    isOpen: boolean,
    onSubmit: (data: CreateEventRequest | UpdateEventRequest) => void,
) => {
    const { t } = useTranslation('admin');
    const schema = useMemo(() => buildEventFormSchema((k, fb) => t(k, fb ?? k)), [t]);

    const {
        watch,
        setValue,
        reset,
        handleSubmit: rhfHandleSubmit,
        formState: { errors, isDirty },
    } = useForm<EventFormValues>({
        resolver: zodResolver(schema),
        defaultValues: toDefaultValues(event),
    });

    useEffect(() => {
        reset(toDefaultValues(event));
    }, [event, isOpen, reset]);

    const values = watch();
    const ptTitle = (values.title?.[DEFAULT_LANGUAGE] ?? '').trim();

    const handleSubmit = async (e?: React.FormEvent) => {
        e?.preventDefault();
        await rhfHandleSubmit(validValues => {
            const payload: CreateEventRequest = {
                title: validValues.title,
                startDate: validValues.startDate,
                endDate: validValues.endDate,
                timeline: validValues.timeline,
                status: validValues.status,
                type: validValues.type,
                locationIsOnline: validValues.locationIsOnline,
                isFeatured: validValues.isFeatured,
                ...(Object.keys(validValues.subtitle).length ? { subtitle: validValues.subtitle } : {}),
                ...(Object.keys(validValues.description).length ? { description: validValues.description } : {}),
                ...(validValues.image ? { image: validValues.image } : {}),
                ...(validValues.locationLabel ? { locationLabel: validValues.locationLabel } : {}),
                ...(validValues.locationCity ? { locationCity: validValues.locationCity } : {}),
                ...(validValues.organizerName ? { organizerName: validValues.organizerName } : {}),
                ...(validValues.priceLabel ? { priceLabel: validValues.priceLabel } : {}),
            };
            onSubmit(payload);
        })(e);
    };

    const setString = (key: 'startDate' | 'endDate' | 'timeline' | 'status' | 'type' | 'image' | 'locationLabel' | 'locationCity' | 'organizerName' | 'priceLabel') => (val: string) => {
        setValue(key, val, { shouldDirty: true, shouldValidate: false });
    };

    const setBool = (key: 'locationIsOnline' | 'isFeatured') => (val: boolean) => {
        setValue(key, val, { shouldDirty: true, shouldValidate: false });
    };

    return {
        startDate: values.startDate,
        setStartDate: setString('startDate'),
        endDate: values.endDate,
        setEndDate: setString('endDate'),
        timeline: values.timeline,
        setTimeline: setString('timeline'),
        status: values.status,
        setStatus: setString('status'),
        type: values.type,
        setType: setString('type'),
        image: values.image,
        setImage: setString('image'),
        locationLabel: values.locationLabel,
        setLocationLabel: setString('locationLabel'),
        locationCity: values.locationCity,
        setLocationCity: setString('locationCity'),
        locationIsOnline: values.locationIsOnline,
        setLocationIsOnline: setBool('locationIsOnline'),
        organizerName: values.organizerName,
        setOrganizerName: setString('organizerName'),
        priceLabel: values.priceLabel,
        setPriceLabel: setString('priceLabel'),
        isFeatured: values.isFeatured,
        setIsFeatured: setBool('isFeatured'),
        title: values.title,
        setTitle: (next: LocalizedString) => setValue('title', next, { shouldDirty: true }),
        subtitle: values.subtitle,
        setSubtitle: (next: LocalizedString) => setValue('subtitle', next, { shouldDirty: true }),
        description: values.description,
        setDescription: (next: LocalizedString) => setValue('description', next, { shouldDirty: true }),
        ptTitle,
        dirty: isDirty,
        errors: {
            title: errors.title?.message as string | undefined,
            startDate: errors.startDate?.message,
            endDate: errors.endDate?.message,
        },
        handleSubmit,
    };
};

export default useEventFormModalState;
