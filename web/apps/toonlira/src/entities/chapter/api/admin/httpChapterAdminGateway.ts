import { api, type ApiResponse, type PageResponse } from '@shared/service/http';
import { uploadMedia } from '@shared/service/mediaService';

import type { ChapterAdminGateway } from '../../model/admin/chapterAdminGateway.port';
import type {
    AdminChapter,
    BulkResult,
    ChapterPage,
    ChapterPageFormat,
    ChapterStatus,
    LegacyChapterImportResult,
    NewPageInput,
} from '../../model/admin/chapterAdmin.types';

type ApiPage = Omit<ChapterPage, 'chapterId'> & { chapterId?: string };
type ApiChapter = Omit<AdminChapter, 'status'> & { status: string; version?: number; pages?: ApiPage[] };

const statusFromApi = (status: string) => status.toLowerCase() as ChapterStatus;
const mapChapter = (chapter: ApiChapter): AdminChapter => ({ ...chapter, status: statusFromApi(chapter.status) });
const mapPages = (chapterId: string, pages?: ApiPage[]): ChapterPage[] =>
    (pages ?? []).map(p => ({ ...p, chapterId: p.chapterId ?? chapterId }));

const inferFormat = (mimeOrName: string): ChapterPageFormat => {
    const lower = mimeOrName.toLowerCase();
    if (lower.includes('png')) return 'png';
    if (lower.includes('webp') || lower.includes('avif')) return 'webp';
    return 'jpg';
};

const resolvePageUploadPayload = async (input: NewPageInput) => {
    if (input.file) {
        const uploaded = await uploadMedia(input.file, 'CHAPTER_PAGE');
        return {
            originalFilename: input.originalFilename || input.file.name,
            imageUrl: uploaded.url,
            thumbnailUrl: uploaded.url,
            width: input.width ?? 0,
            height: input.height ?? 0,
            fileSize: uploaded.sizeBytes,
            format: inferFormat(uploaded.contentType || input.originalFilename),
        };
    }

    const fallbackUrl = input.imageUrl ?? `https://cdn.toonlira.local/chapters/pages/${encodeURIComponent(input.originalFilename)}`;
    return {
        originalFilename: input.originalFilename,
        imageUrl: fallbackUrl,
        thumbnailUrl: input.thumbnailUrl ?? fallbackUrl,
        width: input.width ?? 0,
        height: input.height ?? 0,
        fileSize: input.fileSize ?? 0,
        format: input.format ?? inferFormat(input.originalFilename),
    };
};

export const createHttpChapterAdminGateway = (): ChapterAdminGateway => ({
    async list(query) {
        const response = await api.get<ApiResponse<PageResponse<ApiChapter>>>('/api/admin/chapters', {
            params: { ...query, status: query.status?.map(status => status.toUpperCase()) },
        });
        return { ...response.data.data, content: response.data.data.content.map(mapChapter) };
    },
    async getById(id) {
        const response = await api.get<ApiResponse<ApiChapter>>(`/api/admin/chapters/${id}`);
        return mapChapter(response.data.data);
    },
    async create(data) {
        const response = await api.post<ApiResponse<ApiChapter>>('/api/admin/chapters', { ...data, status: data.status?.toUpperCase() });
        return mapChapter(response.data.data);
    },
    async update(id, data) {
        const response = await api.patch<ApiResponse<ApiChapter>>(`/api/admin/chapters/${id}`, {
            ...data,
            clearScanGroup: data.scanGroupId === null,
        });
        return mapChapter(response.data.data);
    },
    async duplicate(id) {
        const response = await api.post<ApiResponse<ApiChapter>>(`/api/admin/chapters/${id}/duplicate`);
        return mapChapter(response.data.data);
    },
    async softDelete(id) {
        await api.delete(`/api/admin/chapters/${id}`);
    },
    async changeStatus(id, status, opts) {
        const response = await api.post<ApiResponse<ApiChapter>>(`/api/admin/chapters/${id}/status`, {
            status: status.toUpperCase(),
            scheduledAt: opts?.scheduledAt,
        });
        return mapChapter(response.data.data);
    },
    async reorderChapters(titleId, orderedIds) {
        await api.post('/api/admin/chapters/reorder', { titleId, orderedIds });
    },
    async bulkChangeStatus(ids, status) {
        const result: BulkResult = { succeeded: [], failed: [] };
        for (const id of ids) {
            try {
                await this.changeStatus(id, status);
                result.succeeded.push(id);
            } catch {
                result.failed.push({ id, error: { code: 'invalid_transition', from: status, to: status } });
            }
        }
        return result;
    },
    async bulkDelete(ids) {
        const result: BulkResult = { succeeded: [], failed: [] };
        for (const id of ids) {
            try {
                await this.softDelete(id);
                result.succeeded.push(id);
            } catch {
                result.failed.push({ id, error: { code: 'chapter_not_found' } });
            }
        }
        return result;
    },
    async importLegacy(payload) {
        const chapters = payload.chapters.map(chapter => ({ ...chapter, status: chapter.status.toUpperCase() }));
        const response = await api.post<ApiResponse<LegacyChapterImportResult>>('/api/admin/chapters/import-legacy', { chapters });
        return response.data.data;
    },
    async listPages(id) {
        const response = await api.get<ApiResponse<ApiChapter>>(`/api/admin/chapters/${id}`);
        return mapPages(id, response.data.data.pages);
    },
    async addPages(id, files) {
        const previousPages = await this.listPages(id);
        const previousIds = new Set(previousPages.map(p => p.id));
        const payloads = await Promise.all(files.map(resolvePageUploadPayload));
        const response = await api.post<ApiResponse<ApiChapter>>(`/api/admin/chapters/${id}/pages`, {
            pages: payloads,
        });
        const allPages = mapPages(id, response.data.data.pages);
        return allPages.filter(p => !previousIds.has(p.id));
    },
    async removePage(id, pageId) {
        await api.delete(`/api/admin/chapters/${id}/pages/${pageId}`);
    },
    async removePages(id, pageIds) {
        await api.post(`/api/admin/chapters/${id}/pages/bulk-delete`, { pageIds });
        return { succeeded: [...pageIds], failed: [] };
    },
    async replacePage(id, pageId, file) {
        const payload = await resolvePageUploadPayload(file);
        const response = await api.patch<ApiResponse<ApiChapter>>(`/api/admin/chapters/${id}/pages/${pageId}`, payload);
        const pages = mapPages(id, response.data.data.pages);
        const updated = pages.find(p => p.id === pageId);
        if (!updated) {
            throw new Error(`Replaced page ${pageId} not returned by API`);
        }
        return updated;
    },
    async reorderPages(id, orderedIds) {
        const response = await api.post<ApiResponse<ApiChapter>>(`/api/admin/chapters/${id}/pages/reorder`, { orderedIds });
        return mapPages(id, response.data.data.pages);
    },
    async movePage(id, pageId, toPosition) {
        const current = (await this.listPages(id)).sort((a, b) => a.order - b.order);
        const fromIndex = current.findIndex(p => p.id === pageId);
        if (fromIndex === -1) {
            return current;
        }
        const targetIndex = Math.max(0, Math.min(current.length - 1, toPosition - 1));
        const nextIds = current.map(p => p.id);
        const [moved] = nextIds.splice(fromIndex, 1);
        nextIds.splice(targetIndex, 0, moved);
        return this.reorderPages(id, nextIds);
    },
    async retryPageProcessing(id, pageId) {
        const pages = await this.listPages(id);
        const target = pages.find(p => p.id === pageId);
        if (!target) {
            throw new Error(`Page ${pageId} not found`);
        }
        return target;
    },
});
