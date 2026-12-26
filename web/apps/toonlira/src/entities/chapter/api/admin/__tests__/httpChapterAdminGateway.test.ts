import { describe, it, expect } from 'vitest';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';

import { createHttpChapterAdminGateway } from '../httpChapterAdminGateway';

describe('httpChapterAdminGateway — upload de páginas e limpeza compensatória (DT-44)', () => {
    it('remove arquivos órfãos via DELETE /api/media quando POST /api/admin/chapters/{id}/pages falha', async () => {
        const deletedKeys: string[] = [];
        let uploadSeq = 0;

        server.use(
            http.get('*/api/admin/chapters/ch-1', () =>
                HttpResponse.json({
                    success: true,
                    data: { id: 'ch-1', titleId: 't-1', number: '1', status: 'DRAFT', pages: [] },
                }),
            ),
            http.post('*/api/media/upload', () => {
                uploadSeq += 1;
                const key = `chapters/pages/admin/page-${uploadSeq}.webp`;
                return HttpResponse.json(
                    {
                        success: true,
                        data: {
                            key,
                            url: `https://cdn.example.com/${key}`,
                            contentType: 'image/webp',
                            sizeBytes: 128,
                        },
                    },
                    { status: 201 },
                );
            }),
            http.post('*/api/admin/chapters/ch-1/pages', () =>
                HttpResponse.json({ success: false, message: 'Erro de persistência' }, { status: 500 }),
            ),
            http.delete('*/api/media', ({ request }) => {
                const key = new URL(request.url).searchParams.get('key');
                if (key) deletedKeys.push(key);
                return new HttpResponse(null, { status: 204 });
            }),
        );

        const gateway = createHttpChapterAdminGateway();
        const file1 = new File([new Uint8Array([1, 2, 3])], 'p1.webp', { type: 'image/webp' });
        const file2 = new File([new Uint8Array([4, 5, 6])], 'p2.webp', { type: 'image/webp' });

        await expect(
            gateway.addPages('ch-1', [
                { originalFilename: 'p1.webp', file: file1, width: 800, height: 1200 },
                { originalFilename: 'p2.webp', file: file2, width: 800, height: 1200 },
            ]),
        ).rejects.toThrow();

        expect(deletedKeys).toHaveLength(2);
        expect(deletedKeys).toContain('chapters/pages/admin/page-1.webp');
        expect(deletedKeys).toContain('chapters/pages/admin/page-2.webp');
    });

    it('rejeita entrada sem file nem imageUrl em vez de fabricar URL fictícia', async () => {
        server.use(
            http.get('*/api/admin/chapters/ch-1', () =>
                HttpResponse.json({
                    success: true,
                    data: { id: 'ch-1', titleId: 't-1', number: '1', status: 'DRAFT', pages: [] },
                }),
            ),
        );

        const gateway = createHttpChapterAdminGateway();
        await expect(gateway.addPages('ch-1', [{ originalFilename: 'missing.png' }])).rejects.toThrow(/Missing image file or imageUrl/i);
    });

    it('aguarda uploads em voo finalizarem e limpa suas chaves quando um upload irmão falha', async () => {
        const deletedKeys: string[] = [];
        let callIndex = 0;

        server.use(
            http.get('*/api/admin/chapters/ch-1', () =>
                HttpResponse.json({
                    success: true,
                    data: { id: 'ch-1', titleId: 't-1', number: '1', status: 'DRAFT', pages: [] },
                }),
            ),
            http.post('*/api/media/upload', async () => {
                callIndex += 1;
                if (callIndex === 1) {
                    await new Promise(resolve => setTimeout(resolve, 60));
                    return HttpResponse.json(
                        {
                            success: true,
                            data: {
                                key: 'chapters/pages/admin/slow-page.webp',
                                url: 'https://cdn.example.com/slow-page.webp',
                                contentType: 'image/webp',
                                sizeBytes: 128,
                            },
                        },
                        { status: 201 },
                    );
                }
                return HttpResponse.json({ success: false, message: 'Falha imediata no S3' }, { status: 500 });
            }),
            http.delete('*/api/media', ({ request }) => {
                const key = new URL(request.url).searchParams.get('key');
                if (key) deletedKeys.push(key);
                return new HttpResponse(null, { status: 204 });
            }),
        );

        const gateway = createHttpChapterAdminGateway();
        const slowFile = new File([new Uint8Array([1, 2, 3])], 'slow.webp', { type: 'image/webp' });
        const failingFile = new File([new Uint8Array([4, 5, 6])], 'fail.webp', { type: 'image/webp' });

        await expect(
            gateway.addPages('ch-1', [
                { originalFilename: 'slow.webp', file: slowFile, width: 800, height: 1200 },
                { originalFilename: 'fail.webp', file: failingFile, width: 800, height: 1200 },
            ]),
        ).rejects.toThrow();

        expect(deletedKeys).toEqual(['chapters/pages/admin/slow-page.webp']);
    });
});
