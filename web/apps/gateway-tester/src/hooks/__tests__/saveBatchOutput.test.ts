import { describe, expect, it, vi } from 'vitest'
import { saveBatchOutput } from '../saveBatchOutput'

function directoryWith(...existing: string[]) {
  const files = new Set(existing)
  const stream = { write: vi.fn(), close: vi.fn(), abort: vi.fn().mockResolvedValue(undefined) }
  const getFileHandle = vi.fn(async (name: string, options?: FileSystemGetFileOptions) => {
    if (!options?.create && !files.has(name)) throw new DOMException('Missing', 'NotFoundError')
    files.add(name)
    return { createWritable: async () => stream }
  })
  return { directory: { getFileHandle } as unknown as FileSystemDirectoryHandle, stream, getFileHandle }
}

describe('saveBatchOutput', () => {
  it('keeps existing translations when two inputs reduce to the same output name', async () => {
    const { directory, stream, getFileHandle } = directoryWith('page.translated.webp')
    const jpegResult = new Blob(['translated JPEG'])
    const pngResult = new Blob(['translated PNG'])

    await expect(saveBatchOutput(jpegResult, 'page.jpg', directory)).resolves.toBe('page.2.translated.webp')
    await expect(saveBatchOutput(pngResult, 'page.png', directory)).resolves.toBe('page.3.translated.webp')
    expect(stream.write.mock.calls).toEqual([[jpegResult], [pngResult]])
    expect(getFileHandle).not.toHaveBeenCalledWith('page.translated.webp', { create: true })
  })

  it('aborts a failed write and accepts the same output blob on retry', async () => {
    const { directory, stream } = directoryWith()
    const result = new Blob(['translated image'])
    stream.write.mockRejectedValueOnce(new Error('Disk full'))

    await expect(saveBatchOutput(result, 'page.jpg', directory)).rejects.toThrow('Disk full')
    expect(stream.abort).toHaveBeenCalledTimes(1)
    await expect(saveBatchOutput(result, 'page.jpg', directory)).resolves.toBe('page.2.translated.webp')
    expect(stream.write.mock.calls).toEqual([[result], [result]])
  })
})
