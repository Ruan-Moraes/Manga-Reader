function outputName(base: string, number: number): string {
  return `${base}${number === 1 ? '' : `.${number}`}.translated.webp`
}

async function openUnusedFile(directory: FileSystemDirectoryHandle, base: string) {
  for (let number = 1; ; number++) {
    const name = outputName(base, number)
    try {
      await directory.getFileHandle(name)
    } catch (error) {
      if (!(error instanceof DOMException) || error.name !== 'NotFoundError') throw error
      return { name, handle: await directory.getFileHandle(name, { create: true }) }
    }
  }
}

export async function saveBatchOutput(image: Blob, original: string, directory: FileSystemDirectoryHandle | null) {
  const base = original.replace(/\.[^.]+$/, '') || original
  if (directory) {
    const { name, handle } = await openUnusedFile(directory, base)
    const writable = await handle.createWritable()
    try {
      await writable.write(image)
      await writable.close()
    } catch (error) {
      await writable.abort().catch(() => undefined)
      throw error
    }
    return name
  }

  const name = outputName(base, 1)
  const url = URL.createObjectURL(image)
  const link = document.createElement('a')
  link.href = url
  link.download = name
  document.body.appendChild(link)
  try {
    link.click()
  } finally {
    link.remove()
    setTimeout(() => URL.revokeObjectURL(url), 10_000)
  }
  return name
}
