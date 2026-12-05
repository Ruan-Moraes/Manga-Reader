import { afterEach, describe, expect, it, vi } from 'vitest'
import gatewayClient, { readProcessedPage, uuidV7 } from '../gatewayClient'

describe('gateway v2 client', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('sends the page bytes directly to v2 and reports a refusal without resubmitting', async () => {
    const file = new File(['jpeg'], 'page.jpg', { type: 'image/jpeg' })
    const fetchMock = vi.fn().mockResolvedValue(
      Response.json({ code: 'capabilities-unavailable', retryable: true }, { status: 503 }),
    )
    vi.stubGlobal('fetch', fetchMock)

    await expect(
      gatewayClient.processPage('session', file, 'ja', 'pt-BR', {
        widthPx: 40,
        heightPx: 30,
        disclosureVersion: 'volatile-local.v1',
      }),
    ).rejects.toMatchObject({ status: 503, code: 'capabilities-unavailable', retryable: true })

    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(fetchMock).toHaveBeenCalledWith('/api/v2/page-translations', {
      method: 'POST',
      body: file,
      headers: {
        Authorization: 'Bearer session',
        'Content-Type': 'image/jpeg',
        'Idempotency-Key': expect.stringMatching(/^[0-9a-f]{8}-[0-9a-f]{4}-7/),
        'X-Image-Byte-Size': String(file.size),
        'X-Image-Width': '40',
        'X-Image-Height': '30',
        'X-Source-Language': 'ja',
        'X-Target-Language': 'pt-BR',
        'X-Disclosure-Version': 'volatile-local.v1',
      },
    })
  })

  it('splits the binary result into manifest and image', async () => {
    const manifest = new TextEncoder().encode('{"version":"1.2"}')
    const image = new Uint8Array([1, 2, 3])
    const bytes = new ArrayBuffer(12 + manifest.length + image.length)
    const view = new DataView(bytes)
    view.setUint32(0, 0x54565231)
    view.setUint32(4, manifest.length)
    new Uint8Array(bytes, 8, manifest.length).set(manifest)
    view.setUint32(8 + manifest.length, image.length)
    new Uint8Array(bytes, 12 + manifest.length).set(image)
    const page = readProcessedPage(bytes)
    expect(page.manifestJson).toBe('{"version":"1.2"}')
    expect(new Uint8Array(await page.image.arrayBuffer())).toEqual(image)
    expect(() => readProcessedPage(bytes.slice(0, bytes.byteLength - 1))).toThrow('invalid-result')
  })

  it('draws time-ordered UUIDv7 keys, as the gateway requires', () => {
    const key = uuidV7(Date.UTC(2026, 10, 21))
    expect(key).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/)
    expect(key.slice(0, 13).replace('-', '')).toBe(Date.UTC(2026, 10, 21).toString(16).padStart(12, '0'))
  })
})
