import { expect, test } from '@playwright/test';

import { installMockApi } from './fixtures/mockApi';

test.describe('Catálogo, Detalhes da Obra e Leitor de Capítulos (DT-02)', () => {
    test('pesquisa obra, abre detalhes com autores canônicos e lê páginas do capítulo', async ({ page }) => {
        await installMockApi(page, { authenticated: false });

        // 1. Busca global (/search?q=Berserk)
        await page.goto('/search?q=Berserk');
        await expect(page.getByText('Berserk').first()).toBeVisible();

        // 2. Navega para a página de detalhes da obra (/titles/title-berserk)
        await page.goto('/titles/title-berserk');
        await expect(page.getByRole('heading', { name: 'Berserk' })).toBeVisible();
        await expect(page.getByText(/Kentaro Miura/i).first()).toBeVisible();
        await expect(page.getByRole('tab', { name: /capítulos/i })).toHaveAttribute('aria-selected', 'true');

        // 3. Abre o leitor de capítulos (/titles/title-berserk/chapters/1) e valida páginas renderizadas
        await page.goto('/titles/title-berserk/chapters/1');
        const renderedPages = page.locator('img.reader-page-img');
        await expect(renderedPages).toHaveCount(2);
        await expect(renderedPages.first()).toBeVisible();
    });

    test('navega pelo catálogo filtrado (/genres) e exibe resultados paginados', async ({ page }) => {
        await installMockApi(page, { authenticated: false });

        await page.goto('/genres');
        await expect(page.getByText('Berserk').first()).toBeVisible();
    });
});
