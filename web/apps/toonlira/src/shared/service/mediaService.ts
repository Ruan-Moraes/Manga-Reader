import { api, type ApiResponse } from '@shared/service/http';
import { API_URLS } from '@shared/constant/API_URLS';

export type MediaScope =
    | 'AVATAR'
    | 'TITLE_COVER'
    | 'CHAPTER_PAGE'
    | 'NEWS_COVER'
    | 'GROUP_MEDIA'
    | 'EVENT_MEDIA'
    | 'AUTHOR_PHOTO'
    | 'PUBLISHER_LOGO';

export interface MediaUploadResult {
    key: string;
    url: string;
    contentType: string;
    sizeBytes: number;
}

/**
 * Envia um arquivo de imagem para o object storage S3/MinIO via `POST /api/media/upload` (DT-44).
 */
export const uploadMedia = async (file: File, scope: MediaScope): Promise<MediaUploadResult> => {
    const formData = new FormData();
    formData.append('file', file, file.name);
    formData.append('filename', file.name);
    formData.append('scope', scope);

    const response = await api.post<ApiResponse<MediaUploadResult>>(API_URLS.MEDIA_UPLOAD, formData, {
        headers: { 'Content-Type': undefined },
    });

    return response.data.data;
};

/**
 * Remove um objeto previamente enviado ao storage S3/MinIO via `DELETE /api/media?key=...`
 * (usado para limpeza compensatória se a persistência subsequente falhar — DT-44).
 */
export const deleteMedia = async (key: string): Promise<void> => {
    await api.delete(API_URLS.MEDIA, { params: { key } });
};
