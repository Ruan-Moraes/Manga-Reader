import { useCallback, useEffect, useRef, useState } from 'react'
import gatewayClient, { qualityOf, readImageSize, type PageQuality } from '../services/gatewayClient'
import { saveBatchOutput } from './saveBatchOutput'

export type BatchItemStatus = 'pending' | 'processing' | 'saving' | 'done' | 'error' | 'save-error'

export interface BatchItem {
  id: string
  file: File
  status: BatchItemStatus
  savedAs?: string
  quality?: PageQuality
  error?: string
  output?: Blob
}

interface BatchConfig {
  accessToken: string
  disclosureVersion: string
  sourceLanguage: string
  targetLanguage: string
  /** Chosen output folder (File System Access API). Falls back to browser downloads when null. */
  directory: FileSystemDirectoryHandle | null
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
      let output = item.output
      let quality = item.quality
      try {
        if (!output) {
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
          output = result.image
          quality = qualityOf(result.manifestJson)
        }

        patch(item.id, { status: 'saving', error: undefined })
        const name = await saveBatchOutput(output, item.file.name, config.directory)
        patch(item.id, { status: 'done', savedAs: name, quality, output: undefined })
      } catch (error) {
        if (output) stopRef.current = true
        patch(item.id, {
          status: output ? 'save-error' : 'error',
          error: error instanceof Error ? error.message : String(error),
          output,
          quality,
        })
      }
    },
    [patch],
  )

  const start = useCallback(
    async (config: BatchConfig, retryId?: string) => {
      if (runningRef.current) return
      runningRef.current = true
      stopRef.current = false
      setRunning(true)
      try {
        const queue = items.filter((item) => retryId
          ? item.id === retryId && (item.status === 'error' || item.status === 'save-error')
          : item.status === 'pending')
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
