import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Check, Eye, X } from 'lucide-react';

import { getStoredSession } from '@shared/service/session';
import { Button } from '@ui/Button';
import { SquareAvatar } from '@ui/SquareAvatar';

import { initialsFromName } from '../forumData';
import { RichBody } from './RichBody';

interface ForumReplyBoxProps {
    open: boolean;
    onToggle: () => void;
    onSubmit: (content: string) => Promise<void>;
    replyingToName?: string | null;
    onClearReplyTarget?: () => void;
}

export const ForumReplyBox = ({
    open,
    onToggle,
    onSubmit,
    replyingToName = null,
    onClearReplyTarget,
}: ForumReplyBoxProps) => {
    const { t } = useTranslation('forum');
    const session = getStoredSession();
    const initials = initialsFromName(session?.name || 'TL');

    const [text, setText] = useState('');
    const [preview, setPreview] = useState(false);
    const [isSubmitting, setIsSubmitting] = useState(false);

    const insertWrap = (prefix: string, suffix = prefix) => {
        setText(prev => `${prev}${prefix}texto${suffix}`);
    };

    const handlePublish = async () => {
        const trimmed = text.trim();
        if (!trimmed || isSubmitting) return;
        setIsSubmitting(true);
        try {
            await onSubmit(trimmed);
            setText('');
            setPreview(false);
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <div className={`forum-reply ${open ? 'open' : ''}`}>
            <div className="forum-reply-head" onClick={onToggle}>
                <SquareAvatar initials={initials} color="var(--ui-accent)" size={36} />
                {!open ? (
                    <div className="forum-reply-placeholder">{t('ui.replyPlaceholderClosed')}</div>
                ) : (
                    <div className="flex items-center gap-2">
                        <span className="ui-label text-ui-accent">{t('ui.yourReply')}</span>
                        {replyingToName && (
                            <span className="inline-flex items-center gap-1 rounded-ui-full border border-ui-border bg-ui-surface px-2 py-0.5 text-ui-tiny text-ui-fg-subtle">
                                @{replyingToName}
                                {onClearReplyTarget && (
                                    <button
                                        type="button"
                                        onClick={e => {
                                            e.stopPropagation();
                                            onClearReplyTarget();
                                        }}
                                        aria-label={t('ui.close')}
                                    >
                                        <X size={11} />
                                    </button>
                                )}
                            </span>
                        )}
                    </div>
                )}
                {open && (
                    <button
                        type="button"
                        className="forum-icon-btn"
                        onClick={e => {
                            e.stopPropagation();
                            onToggle();
                        }}
                        aria-label={t('ui.close')}
                    >
                        <X size={16} strokeWidth={2} />
                    </button>
                )}
            </div>
            {open && (
                <div className="forum-reply-body">
                    <div className="forum-md-toolbar">
                        <button type="button" title={t('ui.mdBold')} onClick={() => insertWrap('**')}>
                            <strong>B</strong>
                        </button>
                        <button type="button" title={t('ui.mdItalic')} onClick={() => insertWrap('*')}>
                            <em>I</em>
                        </button>
                        <button type="button" title={t('ui.mdQuote')} onClick={() => insertWrap('\n> ', '\n')}>
                            &quot;
                        </button>
                        <button type="button" title={t('ui.mdList')} onClick={() => insertWrap('\n- ', '\n')}>
                            ≡
                        </button>
                        <button type="button" title={t('ui.mdCode')} onClick={() => insertWrap('`')}>
                            {'</>'}
                        </button>
                        <span className="mx-1 h-4 w-px bg-ui-border" />
                        <button
                            type="button"
                            title={t('ui.spoiler')}
                            className="forum-md-spoiler"
                            onClick={() => insertWrap('[spoiler]', '[/spoiler]')}
                        >
                            <Eye size={12} strokeWidth={2} />
                            {t('ui.spoiler')}
                        </button>
                    </div>
                    {preview ? (
                        <div className="min-h-[120px] rounded-ui-xs border border-ui-border bg-ui-surface p-3">
                            <RichBody text={text || t('composer.previewEmpty')} />
                        </div>
                    ) : (
                        <textarea
                            className="forum-md-editor"
                            placeholder={t('ui.replyEditorPlaceholder')}
                            value={text}
                            onChange={e => setText(e.target.value)}
                            rows={5}
                        />
                    )}
                    <div className="forum-reply-footer">
                        <div className="forum-reply-hints">
                            <Check size={11} strokeWidth={2} />
                            <span>{t('ui.replyHints')}</span>
                        </div>
                        <div className="flex gap-2">
                            <Button variant="ghost" onClick={() => setPreview(v => !v)}>
                                {t('ui.preview')}
                            </Button>
                            <Button
                                variant="primary"
                                disabled={!text.trim() || isSubmitting}
                                onClick={() => void handlePublish()}
                            >
                                {t('ui.publishReply')}
                            </Button>
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
};
