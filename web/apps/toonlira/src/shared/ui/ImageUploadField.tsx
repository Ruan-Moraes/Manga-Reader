import { useId, useRef, useState, type DragEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { ImagePlus, Trash2 } from 'lucide-react';

import { uploadMedia, type MediaScope } from '@shared/service/mediaService';

import { Button } from './Button';
import { Input } from './Input';

export interface ImageUploadFieldProps {
    value: string;
    onChange: (url: string) => void;
    scope: MediaScope;
    placeholder?: string;
    allowUrlInput?: boolean;
    showPreview?: boolean;
    disabled?: boolean;
    error?: string;
    inputAriaLabel?: string;
}

export const ImageUploadField = ({
    value,
    onChange,
    scope,
    placeholder = 'https://...',
    allowUrlInput = true,
    showPreview = true,
    disabled = false,
    error,
    inputAriaLabel,
}: ImageUploadFieldProps) => {
    const { t } = useTranslation('common');
    const fileInputId = useId();
    const fileInputRef = useRef<HTMLInputElement>(null);

    const [isUploading, setIsUploading] = useState(false);
    const [isDragOver, setIsDragOver] = useState(false);
    const [uploadError, setUploadError] = useState<string | null>(null);

    const handleFile = async (file: File | undefined) => {
        if (!file || disabled || isUploading) return;
        setUploadError(null);
        setIsUploading(true);
        try {
            const uploaded = await uploadMedia(file, scope);
            onChange(uploaded.url);
        } catch {
            setUploadError(t('mediaUpload.errorGeneric'));
        } finally {
            setIsUploading(false);
        }
    };

    const handleDrop = (event: DragEvent<HTMLDivElement>) => {
        event.preventDefault();
        setIsDragOver(false);
        const file = event.dataTransfer.files?.[0];
        void handleFile(file);
    };

    const displayError = error || uploadError;

    return (
        <div
            onDragOver={e => {
                e.preventDefault();
                if (!disabled) setIsDragOver(true);
            }}
            onDragLeave={() => setIsDragOver(false)}
            onDrop={handleDrop}
            className={`flex flex-col gap-2 rounded-ui-xs border p-2.5 transition-colors ${
                isDragOver ? 'border-ui-accent bg-ui-accent-subtle' : 'border-ui-border bg-ui-surface-muted'
            }`}
        >
            <input
                ref={fileInputRef}
                id={fileInputId}
                type="file"
                accept="image/jpeg,image/png,image/webp,image/avif"
                hidden
                disabled={disabled || isUploading}
                data-testid={`media-upload-input-${scope.toLowerCase()}`}
                onChange={e => {
                    const file = e.target.files?.[0];
                    void handleFile(file);
                    e.target.value = '';
                }}
            />

            <div className="flex flex-wrap items-center gap-2">
                <Button
                    type="button"
                    variant="raised"
                    size="sm"
                    icon={ImagePlus}
                    loading={isUploading}
                    disabled={disabled || isUploading}
                    onClick={() => fileInputRef.current?.click()}
                >
                    {isUploading ? t('mediaUpload.uploading') : t('mediaUpload.uploadButton')}
                </Button>

                {value && (
                    <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        danger
                        icon={Trash2}
                        disabled={disabled || isUploading}
                        onClick={() => {
                            setUploadError(null);
                            onChange('');
                        }}
                    >
                        {t('mediaUpload.remove')}
                    </Button>
                )}

                <span className="text-ui-tiny text-ui-fg-subtle">{t('mediaUpload.dropHint')}</span>
            </div>

            {allowUrlInput && (
                <Input
                    type="text"
                    placeholder={placeholder}
                    value={value}
                    disabled={disabled || isUploading}
                    aria-label={inputAriaLabel}
                    onChange={e => {
                        setUploadError(null);
                        onChange(e.target.value);
                    }}
                />
            )}

            {showPreview && value && (
                <div className="overflow-hidden rounded-ui-xs border border-ui-border bg-ui-secondary">
                    <img
                        src={value}
                        alt={t('mediaUpload.previewAlt')}
                        className="max-h-36 w-full object-contain"
                    />
                </div>
            )}

            {displayError && (
                <p role="alert" className="text-ui-tiny text-ui-danger">
                    {displayError}
                </p>
            )}
        </div>
    );
};

export default ImageUploadField;
