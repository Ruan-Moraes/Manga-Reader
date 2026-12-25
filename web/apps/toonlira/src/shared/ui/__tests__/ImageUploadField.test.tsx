import { useState } from 'react';
import { describe, it, expect } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';

import { server } from '@/test/mocks/server';
import { renderWithProviders } from '@/test/helpers/renderWithProviders';
import { ImageUploadField } from '@ui/ImageUploadField';

const ControlledUpload = () => {
    const [url, setUrl] = useState('');
    return <ImageUploadField scope="TITLE_COVER" value={url} onChange={setUrl} inputAriaLabel="Capa" />;
};

describe('ImageUploadField (DT-44)', () => {
    it('envia arquivo via POST /api/media/upload e preenche URL + pré-visualização', async () => {
        const user = userEvent.setup();
        renderWithProviders(<ControlledUpload />);

        const input = screen.getByTestId('media-upload-input-title_cover');
        const file = new File(['png-data'], 'cover.png', { type: 'image/png' });
        await user.upload(input, file);

        await waitFor(() => {
            expect(screen.getByLabelText('Capa')).toHaveValue(
                'https://cdn.toonlira.local/toonlira-media/title_cover/user-1/cover.png',
            );
        });
        expect(screen.getByRole('img')).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: /remover/i }));
        expect(screen.getByLabelText('Capa')).toHaveValue('');
    });

    it('exibe mensagem de erro acessível quando o upload falha', async () => {
        const user = userEvent.setup();
        server.use(
            http.post('*/api/media/upload', () =>
                HttpResponse.json({ success: false, message: 'Formato inválido' }, { status: 422 }),
            ),
        );

        renderWithProviders(<ControlledUpload />);
        const input = screen.getByTestId('media-upload-input-title_cover');
        await user.upload(input, new File(['bad'], 'bad.png', { type: 'image/png' }));

        expect(await screen.findByRole('alert')).toBeInTheDocument();
    });
});
