import { useCallback, useEffect, useRef, useState } from 'react'
import gatewayClient, { qualityOf, readImageSize, type PageQuality } from '../services/gatewayClient'

export type BatchItemStatus = 'pending' | 'processing' | 'saving' | 'done' | 'error'

export interface BatchItem {
  id: string
  file: File
  status: BatchItemStatus
  savedAs?: string
  quality?: PageQuality
  error?: string
}

interface BatchConfig {
  accessToken: string
  disclosureVersion: string
  sourceLanguage: string
  targetLanguage: string
  /** Chosen output folder (File System Access API). Falls back to browser downloads when null. */
  directory: FileSystemDirectoryHandle | null
}

function outputName(original: string): string {
  return `${original.replace(/\.[^.]+$/, '')}.translated.webp`
}

async function saveBlob(blob: Blob, name: string, directory: FileSystemDirectoryHandle | null) {
  if (directory) {
    const handle = await directory.getFileHandle(name, { create: true })
    const writable = await handle.createWritable()
    await writable.write(blob)
    await writable.close()
    return
  }
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = name
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 10_000)
}

export function useBatchTranslation() {
  const [items, setItems] = useState<BatchItem[]>([])
  const [running, setRunning] = useState(false)
  const stopRef = useRef(false)
  const runningRef = useRef(false)

  useEffect(() => () => {
    stopRef.current = true
  }, [])

  const patch = useCallback((id: string, changes: Partial<BatchItem>) => {
    setItems((prev) => prev.map((item) => (item.id === id ? { ...item, ...changes } : item)))
  }, [])

  const addFiles = useCallback((files: File[]) => {
    const images = files.filter((file) => ['image/jpeg', 'image/png', 'image/webp'].includes(file.type))
    setItems((prev) => [
      ...prev,
      ...images.map((file) => ({ id: crypto.randomUUID(), file, status: 'pending' as const })),
    ])
  }, [])

  const clearFinished = useCallback(() => {
    setItems((prev) => prev.filter((item) => item.status !== 'done' && item.status !== 'error'))
  }, [])

  const stop = useCallback(() => {
    stopRef.current = true
  }, [])

  const processItem = useCallback(
    async (item: BatchItem, config: BatchConfig) => {
      try {
        patch(item.id, { status: 'processing', error: undefined })
        const size = await readImageSize(item.file)
        if (stopRef.current) {
          patch(item.id, { status: 'pending' })
          return
        }

        const result = await gatewayClient.processPage(
          config.accessToken,
          item.file,
          config.sourceLanguage,
          config.targetLanguage,
          { ...size, disclosureVersion: config.disclosureVersion },
        )
        patch(item.id, { status: 'saving' })
        const name = outputName(item.file.name)
        await saveBlob(result.image, name, config.directory)
        patch(item.id, { status: 'done', savedAs: name, quality: qualityOf(result.manifestJson) })
      } catch (error) {
        patch(item.id, { status: 'error', error: error instanceof Error ? error.message : String(error) })
      }
    },
    [patch],
  )

  const start = useCallback(
    async (config: BatchConfig) => {
      if (runningRef.current) return
      runningRef.current = true
      stopRef.current = false
      setRunning(true)
      try {
        const queue = items.filter((item) => item.status === 'pending' || item.status === 'error')
        for (const item of queue) {
          if (stopRef.current) break
          await processItem(item, config)
        }
      } finally {
        runningRef.current = false
        setRunning(false)
      }
    },
    [items, processItem],
  )

  return { items, running, addFiles, clearFinished, start, stop }
}
