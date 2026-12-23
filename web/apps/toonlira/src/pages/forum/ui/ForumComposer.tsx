import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQueryClient } from '@tanstack/react-query';
import { Check, Eye, Plus, X } from 'lucide-react';

import { ROUTES } from '@shared/constant/ROUTES';
import { QUERY_KEYS } from '@shared/constant/QUERY_KEYS';
import useAppNavigate from '@shared/hook/useAppNavigate';
import { getStoredSession } from '@shared/service/session';
import { requireAuth } from '@shared/service/util/requireAuth';
import { createForumTopic } from '@entities/forum';
import { Button } from '@ui/Button';
import { SquareAvatar } from '@ui/SquareAvatar';

import { buildForumComposerSchema, type ForumComposerFormValues } from '../model/forumComposerSchema';
import { FORUM_CATEGORIES, FORUM_TAGS, initialsFromName } from './forumData';
import { forumIcon } from './forumIcons';
import { RichBody } from './parts/RichBody';
import './forum.css';

const ForumComposer = () => {
    const { t } = useTranslation('forum');
    const navigate = useAppNavigate();
    const queryClient = useQueryClient();
    const session = getStoredSession();
    const onClose = () => navigate(ROUTES.FORUM);

    const [step, setStep] = useState<'write' | 'preview'>('write');

    const schema = useMemo(() => buildForumComposerSchema(t), [t]);

    const {
        register,
        handleSubmit,
        watch,
        setValue,
        formState: { errors, isSubmitting },
    } = useForm<ForumComposerFormValues>({
        resolver: zodResolver(schema),
        defaultValues: {
            category: 'Geral',
            title: '',
            body: '',
            tags: ['discussao'],
        },
    });

    const category = watch('category');
    const title = watch('title');
    const body = watch('body');
    const tags = watch('tags');

    const toggleTag = (tg: string) => {
        const next = tags.includes(tg) ? tags.filter(x => x !== tg) : [...tags, tg];
        setValue('tags', next, { shouldDirty: true });
    };

    const insertMarkdown = (prefix: string, suffix = prefix) => {
        setValue('body', `${body}${prefix}texto${suffix}`, { shouldDirty: true, shouldValidate: false });
    };

    const composerCats = FORUM_CATEGORIES.filter(c => c.key !== 'home');
    const now = new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
    const authorName = session?.name || 'Leitor';
    const authorHandle = authorName.toLowerCase().replace(/\s+/g, '');

    const onSubmit = async (values: ForumComposerFormValues) => {
        if (!requireAuth(t('ui.publishTopic'))) return;
        const created = await createForumTopic({
            title: values.title.trim(),
            content: values.body.trim(),
            category: values.category,
            tags: values.tags,
        });
        await queryClient.invalidateQueries({ queryKey: [QUERY_KEYS.FORUM_TOPICS] });
        navigate(ROUTES.FORUM_TOPIC(created.id));
    };

    return (
        <div className="composer-overlay" onClick={onClose}>
            <form
                className="composer-shell"
                onClick={e => e.stopPropagation()}
                onSubmit={e => void handleSubmit(onSubmit)(e)}
                noValidate
            >
                <header className="composer-head">
                    <div>
                        <div className="ui-label mb-1 inline-flex items-center gap-1.5 text-ui-accent">
                            <Plus size={13} strokeWidth={2} />
                            {t('ui.newTopic')}
                        </div>
                        <h2 className="composer-title">{t('ui.composerTitle')}</h2>
                    </div>
                    <button type="button" onClick={onClose} className="forum-icon-btn" aria-label={t('ui.close')}>
                        <X size={20} strokeWidth={2} />
                    </button>
                </header>

                <div className="composer-steps">
                    <button type="button" onClick={() => setStep('write')} className={`composer-step ${step === 'write' ? 'active' : ''}`}>
                        {t('ui.stepWrite')}
                    </button>
                    <button type="button" onClick={() => setStep('preview')} className={`composer-step ${step === 'preview' ? 'active' : ''}`}>
                        {t('ui.stepPreview')}
                    </button>
                </div>

                <div className="composer-body">
                    {step === 'write' ? (
                        <>
                            <div className="composer-row">
                                <label className="composer-label">
                                    <span className="ui-label">{t('ui.categoryLabel')}</span>
                                    <span className="ml-2 text-[11px] font-ui-normal tracking-normal normal-case text-ui-fg-subtle">
                                        {t('ui.categoryHint')}
                                    </span>
                                </label>
                                <div className="composer-cats">
                                    {composerCats.map(c => {
                                        const Icon = forumIcon[c.icon] ?? forumIcon.forum;
                                        return (
                                            <button
                                                key={c.key}
                                                type="button"
                                                onClick={() => setValue('category', c.key, { shouldValidate: true })}
                                                className={`composer-cat ${category === c.key ? 'active' : ''}`}
                                            >
                                                <Icon size={14} strokeWidth={2} />
                                                {t(`categories.${c.key}`, { defaultValue: c.label })}
                                            </button>
                                        );
                                    })}
                                </div>
                                {errors.category && (
                                    <p role="alert" className="mt-1 text-ui-tiny text-ui-danger">
                                        {errors.category.message}
                                    </p>
                                )}
                            </div>

                            <div className="composer-row">
                                <label htmlFor="forum-composer-title" className="composer-label">
                                    <span className="ui-label">{t('ui.titleLabel')}</span>
                                    <span className={`ml-auto text-[11px] font-ui-bold ${title.length > 120 ? 'text-ui-danger' : 'text-ui-fg-subtle'}`}>
                                        {title.length}/120
                                    </span>
                                </label>
                                <input
                                    id="forum-composer-title"
                                    className="composer-title-input"
                                    placeholder={t('ui.titlePlaceholder')}
                                    maxLength={120}
                                    {...register('title')}
                                />
                                {errors.title && (
                                    <p role="alert" className="mt-1 text-ui-tiny text-ui-danger">
                                        {errors.title.message}
                                    </p>
                                )}
                            </div>

                            <div className="composer-row">
                                <label className="composer-label">
                                    <span className="ui-label">{t('ui.tagsLabel')}</span>
                                    <span className="ml-2 text-[11px] font-ui-normal tracking-normal normal-case text-ui-fg-subtle">
                                        {t('ui.tagsHint')}
                                    </span>
                                </label>
                                <div className="composer-tags">
                                    {Object.entries(FORUM_TAGS).map(([k, tg]) => {
                                        const active = tags.includes(k);
                                        return (
                                            <button
                                                key={k}
                                                type="button"
                                                onClick={() => toggleTag(k)}
                                                className={`forum-tag forum-tag-${tg.tone} composer-tag ${active ? 'active' : ''}`}
                                            >
                                                {active && <Check size={11} strokeWidth={2} />}
                                                {tg.label}
                                            </button>
                                        );
                                    })}
                                </div>
                            </div>

                            <div className="composer-row">
                                <label htmlFor="forum-composer-body" className="composer-label">
                                    <span className="ui-label">{t('ui.contentLabel')}</span>
                                    <span className="ml-2 text-[11px] font-ui-normal tracking-normal normal-case text-ui-fg-subtle">
                                        {t('ui.contentHintBefore')} <span className="text-ui-accent">[spoiler]</span> {t('ui.contentHintAfter')}
                                    </span>
                                </label>
                                <div className="forum-md-toolbar composer-toolbar">
                                    <button type="button" title={t('ui.mdBold')} onClick={() => insertMarkdown('**')}>
                                        <strong>B</strong>
                                    </button>
                                    <button type="button" title={t('ui.mdItalic')} onClick={() => insertMarkdown('*')}>
                                        <em>I</em>
                                    </button>
                                    <button type="button" title={t('ui.mdQuote')} onClick={() => insertMarkdown('\n> ', '\n')}>
                                        &quot;
                                    </button>
                                    <button type="button" title={t('ui.mdList')} onClick={() => insertMarkdown('\n- ', '\n')}>
                                        ≡
                                    </button>
                                    <button type="button" title={t('ui.mdCode')} onClick={() => insertMarkdown('`')}>
                                        {'</>'}
                                    </button>
                                    <button type="button" title={t('ui.mdLink')} onClick={() => insertMarkdown('[', '](https://)')}>
                                        ⊕
                                    </button>
                                    <span className="mx-1 h-4 w-px bg-ui-border" />
                                    <button
                                        type="button"
                                        title={t('ui.spoiler')}
                                        className="forum-md-spoiler"
                                        onClick={() => insertMarkdown('[spoiler]', '[/spoiler]')}
                                    >
                                        <Eye size={12} strokeWidth={2} />
                                        {t('ui.spoiler')}
                                    </button>
                                    <span className="flex-1" />
                                    <span className="text-[10px] font-ui-bold tracking-wider uppercase text-ui-tertiary">
                                        {t('ui.charCount', { count: body.length })}
                                    </span>
                                </div>
                                <textarea
                                    id="forum-composer-body"
                                    className="composer-editor"
                                    placeholder={t('ui.contentPlaceholder')}
                                    rows={9}
                                    {...register('body')}
                                />
                                {errors.body && (
                                    <p role="alert" className="mt-1 text-ui-tiny text-ui-danger">
                                        {errors.body.message}
                                    </p>
                                )}
                            </div>
                        </>
                    ) : (
                        <div className="composer-preview">
                            <div className="forum-topic-meta">
                                <span className="forum-topic-cat">{t(`categories.${category}`, { defaultValue: category })}</span>
                                <span className="flex-1" />
                                <span className="forum-topic-when">{t('ui.fewSecondsAgo')}</span>
                            </div>
                            <h1 className="forum-topic-title">
                                {title || <span className="text-ui-tertiary">{t('ui.previewTitlePlaceholder')}</span>}
                            </h1>
                            <div className="forum-topic-tags">
                                {tags.map(tg => {
                                    const tag = FORUM_TAGS[tg];
                                    if (!tag) return null;
                                    return (
                                        <span key={tg} className={`forum-tag forum-tag-${tag.tone}`}>
                                            {tag.label}
                                        </span>
                                    );
                                })}
                            </div>
                            <div className="forum-topic-author">
                                <div className="forum-topic-author-block">
                                    <SquareAvatar initials={initialsFromName(authorName)} color="var(--ui-accent)" size={42} />
                                    <div>
                                        <span className="text-sm font-ui-extrabold tracking-wider text-ui-fg">{authorName}</span>
                                        <div className="mt-0.5 text-[11px] text-ui-fg-subtle">@{authorHandle}</div>
                                    </div>
                                </div>
                            </div>
                            <div className="forum-topic-content mt-4">
                                {body ? (
                                    <RichBody text={body} />
                                ) : (
                                    <p className="italic text-ui-tertiary">{t('ui.previewBodyPlaceholder')}</p>
                                )}
                            </div>
                        </div>
                    )}
                </div>

                <footer className="composer-foot">
                    <div className="composer-meta">
                        <Check size={12} strokeWidth={2} />
                        <span>{t('ui.draftSaved', { time: now })}</span>
                    </div>
                    <div className="flex flex-wrap gap-2">
                        <Button type="button" variant="ghost" onClick={onClose}>
                            {t('ui.cancel')}
                        </Button>
                        {step === 'write' ? (
                            <Button type="button" variant="raised" onClick={() => setStep('preview')}>
                                {t('ui.toPreview')}
                            </Button>
                        ) : (
                            <Button type="button" variant="raised" onClick={() => setStep('write')}>
                                {t('ui.toBack')}
                            </Button>
                        )}
                        <Button type="submit" variant="primary" icon={Check} disabled={isSubmitting}>
                            {isSubmitting ? t('composer.publishingButton') : t('ui.publishTopic')}
                        </Button>
                    </div>
                </footer>
            </form>
        </div>
    );
};

export default ForumComposer;
