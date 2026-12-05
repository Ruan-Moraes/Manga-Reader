import { useState } from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import gatewayClient from './services/gatewayClient'
import BatchPanel from './BatchPanel'
import ValidationPanel from './ValidationPanel'
import ResultsPage from './results/ResultsPage'
import ChapterViewer from './results/ChapterViewer'
import { useHashRoute } from './results/useHashRoute'
import type { Installation, Session } from './services/gatewayClient'

export default function App() {
  const [screen, runId, chapterId] = useHashRoute()
  if (screen === 'resultados') {
    return runId && chapterId ? <ChapterViewer runId={runId} chapterId={chapterId} /> : <ResultsPage runId={runId} />
  }
  return <Tester />
}

function Tester() {
  const [installation, setInstallation] = useState<Installation | null>(null)
  const [session, setSession] = useState<Session | null>(null)

  // Capabilities query
  const { data: capabilities, isLoading: capLoading } = useQuery({
    queryKey: ['capabilities'],
    queryFn: () => gatewayClient.getCapabilities(),
    refetchInterval: 10000,
  })

  // Installation mutation
  const createInstallationMutation = useMutation({
    mutationFn: () => gatewayClient.createInstallation(),
    onSuccess: (data) => {
      setInstallation(data)
      setSession(null)
    },
  })

  // Session mutation
  const createSessionMutation = useMutation({
    mutationFn: () =>
      gatewayClient.createSession(installation!.installationRef, installation!.credential),
    onSuccess: (data) => {
      setSession(data)
    },
  })

  const handleCreateInstallation = () => {
    createInstallationMutation.mutate()
  }

  const handleCreateSession = () => {
    createSessionMutation.mutate()
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-100 to-slate-200 dark:from-slate-900 dark:to-slate-800">
      <div className="container mx-auto p-4 max-w-6xl">
        {/* Header */}
        <div className="mb-8 pt-8">
          <h1 className="text-4xl font-bold text-slate-900 dark:text-white mb-2">
            🚀 Gateway Tester
          </h1>
          <p className="text-lg text-slate-600 dark:text-slate-300">
            Ferramenta para testar e debugar o Translation Gateway
          </p>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Left Column - Status & Setup */}
          <div className="space-y-6">
            {/* Capabilities Status */}
            <div className="bg-white dark:bg-slate-800 rounded-lg shadow-lg p-6">
              <h2 className="text-xl font-semibold mb-4 text-slate-900 dark:text-white">
                📊 Status Gateway
              </h2>
              {capLoading ? (
                <div className="animate-pulse space-y-2">
                  <div className="h-2 bg-slate-200 dark:bg-slate-700 rounded w-3/4" />
                </div>
              ) : capabilities ? (
                <div className="space-y-2 text-sm">
                  <p className="text-green-600 dark:text-green-400">{capabilities.enabled ? 'Gateway disponível para tradução' : 'Gateway online · tradução desativada'}</p>
                  <p className="text-slate-600 dark:text-slate-300">
                    Gerado: {new Date(capabilities.generatedAt).toLocaleTimeString()}
                  </p>
                  <p className="text-slate-600 dark:text-slate-300">
                    Válido até: {new Date(capabilities.validUntil).toLocaleTimeString()}
                  </p>
                  <p className="font-mono text-xs text-slate-500 dark:text-slate-400 break-all">
                    ETag: {capabilities.etag}
                  </p>
                </div>
              ) : (
                <p className="text-red-600 dark:text-red-400">Não foi possível obter as capacidades do gateway</p>
              )}
            </div>

            {/* Installation Setup */}
            <div className="bg-white dark:bg-slate-800 rounded-lg shadow-lg p-6">
              <h2 className="text-xl font-semibold mb-4 text-slate-900 dark:text-white">
                🔧 Setup
              </h2>
              <button
                onClick={handleCreateInstallation}
                disabled={createInstallationMutation.isPending || !capabilities?.enabled}
                className="w-full bg-blue-600 hover:bg-blue-700 disabled:bg-blue-400 text-white font-semibold py-2 px-4 rounded-lg transition"
              >
                {createInstallationMutation.isPending ? 'Criando...' : 'Criar Instalação'}
              </button>
              {createInstallationMutation.isError && (
                <p role="alert" className="mt-2 text-sm text-red-600 dark:text-red-300">
                  Não foi possível criar a instalação.
                </p>
              )}

              {installation && (
                <div className="mt-4 p-3 bg-blue-50 dark:bg-blue-950 rounded-lg space-y-2">
                  <p className="text-sm font-semibold text-blue-900 dark:text-blue-100">
                    Instalação Criada ✓
                  </p>
                  <p className="text-xs font-mono text-blue-700 dark:text-blue-300 break-all">
                    Ref: {installation.installationRef}
                  </p>
                  <p className="text-xs font-mono text-blue-700 dark:text-blue-300 break-all">
                    Cred: {installation.credential}
                  </p>

                  <button
                    onClick={handleCreateSession}
                    disabled={createSessionMutation.isPending || !capabilities?.enabled}
                    className="w-full mt-2 bg-green-600 hover:bg-green-700 disabled:bg-green-400 text-white font-semibold py-2 px-4 rounded-lg transition"
                  >
                    {createSessionMutation.isPending ? 'Criando Sessão...' : 'Criar Sessão'}
                  </button>
                  {createSessionMutation.isError && (
                    <p role="alert" className="text-sm text-red-600 dark:text-red-300">
                      Não foi possível criar a sessão.
                    </p>
                  )}
                </div>
              )}

              {session && (
                <div className="mt-4 p-3 bg-green-50 dark:bg-green-950 rounded-lg space-y-2">
                  <p className="text-sm font-semibold text-green-900 dark:text-green-100">
                    Sessão Ativa ✓
                  </p>
                  <p className="text-xs font-mono text-green-700 dark:text-green-300 break-all">
                    Token: {session.accessToken.slice(0, 20)}...
                  </p>
                  <p className="text-xs text-green-700 dark:text-green-300">
                    Válida até: {new Date(session.expiresAt).toLocaleTimeString()}
                  </p>
                </div>
              )}
            </div>
          </div>

          {/* Translation tools */}
          <div className="lg:col-span-2 space-y-6">
            {capabilities?.enabled && (
              <ValidationPanel
                disclosureVersion={capabilities.disclosure.version}
                pairs={capabilities.supportedPairs}
              />
            )}

            {session && capabilities?.enabled && capabilities.supportedPairs.length > 0 && (
              <BatchPanel
                accessToken={session.accessToken}
                disclosureVersion={capabilities.disclosure.version}
                pairs={capabilities.supportedPairs}
                dailyQuota={capabilities.dailyInstallationQuota}
              />
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="mt-8 p-4 bg-slate-100 dark:bg-slate-800 rounded-lg text-center text-sm text-slate-600 dark:text-slate-400">
          <p>
            Gateway Tester v0.1.0 • Conectado a: <code>/api</code>
          </p>
        </div>
      </div>
    </div>
  )
}
