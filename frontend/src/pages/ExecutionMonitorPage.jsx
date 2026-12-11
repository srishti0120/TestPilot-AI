import { useEffect, useState, useCallback } from 'react'
import { Play, Square, RotateCcw, ChevronDown, ChevronUp, AlertCircle, CheckCircle, XCircle, Loader2 } from 'lucide-react'
import { useParams, useSearchParams } from 'react-router-dom'
import apiClient from '../api/client'
import { useProjectVersion, VersionSelector } from '../context/ProjectVersionContext'

const TERMINAL_STATUSES = ['SUCCESS', 'FAILED', 'PARTIAL_SUCCESS', 'CANCELLED', 'COMPILATION_FAILED', 'EXECUTION_ERROR']

const STATUS_COLORS = {
  QUEUED: 'bg-slate-500/20 text-slate-400',
  PREPARING: 'bg-blue-500/20 text-blue-400',
  COMPILING: 'bg-amber-500/20 text-amber-400',
  EXECUTING: 'bg-sky-500/20 text-sky-400',
  PARSING_RESULTS: 'bg-purple-500/20 text-purple-400',
  FINALIZING: 'bg-indigo-500/20 text-indigo-400',
  COMPLETED: 'bg-emerald-500/20 text-emerald-400',
  RUNNING: 'bg-sky-500/20 text-sky-400',
  SUCCESS: 'bg-emerald-500/20 text-emerald-400',
  PARTIAL_SUCCESS: 'bg-amber-500/20 text-amber-400',
  FAILED: 'bg-rose-500/20 text-rose-400',
  CANCELLED: 'bg-slate-500/20 text-slate-400',
  COMPILATION_FAILED: 'bg-rose-500/20 text-rose-400',
  EXECUTION_ERROR: 'bg-rose-500/20 text-rose-400',
  ERROR: 'bg-rose-500/20 text-rose-400',
  default: 'bg-slate-500/20 text-slate-400',
}

const STATUS_ICONS = {
  RUNNING: Loader2,
  SUCCESS: CheckCircle,
  PARTIAL_SUCCESS: AlertCircle,
  FAILED: XCircle,
  CANCELLED: Square,
  default: Loader2,
}

export default function ExecutionMonitorPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const { executionId: routeExecutionId } = useParams()
  const { versions, selectedVersionId, setSelectedVersionId, loading: versionsLoading } = useProjectVersion()
  const [execution, setExecution] = useState(null)
  const [logs, setLogs] = useState([])
  const [results, setResults] = useState([])
  const [running, setRunning] = useState(false)
  const [lastSeqNo, setLastSeqNo] = useState(0)
  const [polling, setPolling] = useState(false)
  const [error, setError] = useState('')
  const [expandedLogs, setExpandedLogs] = useState(true)
  const [suites, setSuites] = useState([])
  const [selectedVersionIdLocal, setSelectedVersionIdLocal] = useState(selectedVersionId || '')
  const [selectedSuiteId, setSelectedSuiteId] = useState('')

  const executionId = routeExecutionId || searchParams.get('executionId')
  const versionId = searchParams.get('versionId')
  const suiteId = searchParams.get('suiteId')
  const StatusIcon = STATUS_ICONS[execution?.status] || STATUS_ICONS.default

  const fetchSuites = async (vId) => {
    try {
      const res = await apiClient.get('/generation/versions/' + vId + '/suites')
      setSuites(res.data.data || [])
    } catch (err) {
      console.error('Failed to fetch suites:', err)
    }
  }

  const fetchExecution = useCallback(async () => {
    if (!executionId) return null
    try {
      const res = await apiClient.get('/executions/' + executionId)
      setExecution(res.data.data)
      return res.data.data
    } catch (err) {
      console.error('Failed to fetch execution:', err)
      setError(err.response?.data?.message || 'Failed to fetch execution')
      return null
    }
  }, [executionId])

  const fetchLogs = useCallback(async () => {
    if (!executionId) return
    try {
      const res = await apiClient.get('/executions/' + executionId + '/logs', {
        params: { afterSeqNo: lastSeqNo }
      })
      const newLogs = res.data.data || []
      if (newLogs.length > 0) {
        setLogs(prev => [...prev, ...newLogs])
        setLastSeqNo(prev => Math.max(prev, ...newLogs.map(l => l.seqNo)))
      }
    } catch (err) {
      console.error('Failed to fetch logs:', err)
    }
  }, [executionId, lastSeqNo])

  const fetchResults = useCallback(async () => {
    if (!executionId) return
    try {
      const res = await apiClient.get('/executions/' + executionId + '/results')
      setResults(res.data.data || [])
    } catch (err) {
      console.error('Failed to fetch results:', err)
    }
  }, [executionId])

  const startExecution = async () => {
    setError('')
    if (!selectedVersionIdLocal || !selectedSuiteId) {
      setError('Please select a version and test suite')
      return
    }
    try {
      const res = await apiClient.post('/executions', {
        versionId: selectedVersionIdLocal,
        suiteId: selectedSuiteId,
        runCoverage: true,
        runMutation: false,
        timeoutSeconds: 180
      })
      const newExecution = res.data.data
      setExecution(newExecution)
      setLogs([])
      setResults([])
      setLastSeqNo(0)
      setRunning(true)
      setPolling(true)
      setSearchParams({ versionId: selectedVersionIdLocal, suiteId: selectedSuiteId, executionId: newExecution.id })
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to start execution')
    }
  }

  const cancelExecution = async () => {
    if (!executionId) return
    try {
      await apiClient.post('/executions/' + executionId + '/cancel')
      setRunning(false)
      setPolling(false)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to cancel execution')
    }
  }

  // Adopt a version selected elsewhere in the app when this page mounts empty.
  useEffect(() => {
    if (!selectedVersionIdLocal && selectedVersionId) {
      setSelectedVersionIdLocal(selectedVersionId)
    }
  }, [selectedVersionId])

  useEffect(() => {
    if (versionId) {
      setSelectedVersionIdLocal(versionId)
      setSelectedVersionId(versionId)
      fetchSuites(versionId)
    }
  }, [versionId])

  useEffect(() => {
    if (suiteId) {
      setSelectedSuiteId(suiteId)
    }
  }, [suiteId])

  useEffect(() => {
    if (!executionId) {
      setExecution(null)
      setLogs([])
      setResults([])
      setRunning(false)
      setPolling(false)
      return
    }
    setLogs([])
    setResults([])
    setLastSeqNo(0)
    setError('')
    fetchExecution().then((data) => {
      if (!data) {
        setRunning(false)
        setPolling(false)
        return
      }
      const terminal = TERMINAL_STATUSES.includes(data.status)
      setRunning(!terminal)
      setPolling(!terminal)
      if (terminal) {
        fetchResults()
      }
    })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [executionId])

  useEffect(() => {
    if (!polling || !execution) return

    const interval = setInterval(async () => {
      await fetchLogs()
      const updated = await fetchExecution()
      if (updated && TERMINAL_STATUSES.includes(updated.status)) {
        setRunning(false)
        setPolling(false)
        await fetchResults()
      }
    }, 1000)

    return () => clearInterval(interval)
  }, [polling, execution, fetchLogs, fetchExecution, fetchResults])

  const handleVersionChange = (vId) => {
    setSelectedVersionIdLocal(vId)
    setSelectedVersionId(vId)
    setSelectedSuiteId('')
    fetchSuites(vId)
    setSearchParams({ versionId: vId })
  }

  const handleSuiteChange = (sId) => {
    setSelectedSuiteId(sId)
    setSearchParams({ versionId: selectedVersionIdLocal, suiteId: sId })
  }

  // No version and no active execution - show inline selection UI
  if (!selectedVersionIdLocal && !executionId) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Execution Monitor</h1>
          <p className="text-sm text-slate-400">Real-time test execution with live logs and results</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="mb-6">
            <h3 className="text-lg font-medium text-white mb-2">Select Project Version</h3>
            <p className="text-sm text-slate-400 mb-4">Choose a project version to start test execution.</p>
            <VersionSelector
              value={selectedVersionIdLocal}
              onChange={handleVersionChange}
            />
          </div>
          {selectedVersionIdLocal && (
            <div className="mb-6">
              <h3 className="text-lg font-medium text-white mb-2">Select Test Suite</h3>
              <p className="text-sm text-slate-400 mb-4">Choose a compiled test suite to execute.</p>
              <select
                value={selectedSuiteId}
                onChange={(e) => handleSuiteChange(e.target.value)}
                className="w-full max-w-md px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
              >
                <option value="">Select a suite...</option>
                {suites.filter(s => s.compiled).map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.testClassName} ({s.generationMode})
                  </option>
                ))}
              </select>
            </div>
          )}
          {selectedVersionIdLocal && selectedSuiteId && (
            <button
              onClick={startExecution}
              disabled={running}
              className="px-6 py-3 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold transition-colors"
            >
              <Play className="w-5 h-5 inline mr-2" />
              Start Execution
            </button>
          )}
        </div>
      </div>
    )
  }

  if (versionsLoading) {
    return (
      <div className="min-h-[400px] flex items-center justify-center">
        <div className="text-center text-slate-400">
          <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-sky-500 mx-auto mb-4"></div>
          Loading execution...
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-white">Execution Monitor</h1>
          <p className="text-sm text-slate-400">Real-time test execution with live logs and results</p>
        </div>
        <div className="flex items-center gap-2">
          <select
            value={selectedVersionIdLocal}
            onChange={(e) => handleVersionChange(e.target.value)}
            className="px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
          >
            <option value="">Select version...</option>
            {versions.map((v) => (
              <option key={v.id} value={v.id}>
                {v.projectName} - v{v.versionNumber} ({v.analysisStatus})
              </option>
            ))}
          </select>
          <select
            value={selectedSuiteId}
            onChange={(e) => handleSuiteChange(e.target.value)}
            className="px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
          >
            <option value="">Select suite...</option>
            {suites.filter(s => s.compiled).map((s) => (
              <option key={s.id} value={s.id}>
                {s.testClassName} ({s.generationMode})
              </option>
            ))}
          </select>
          <button
            onClick={startExecution}
            disabled={running || !selectedSuiteId}
            className="px-4 py-2 rounded-lg bg-sky-500 hover:bg-sky-400 disabled:opacity-50 text-slate-950 text-sm font-semibold transition-colors flex items-center gap-2"
          >
            <Play className="w-4 h-4" />
            {running ? 'Running...' : 'Start Execution'}
          </button>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-sm">
          {error}
        </div>
      )}

      {!execution ? (
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60 text-center">
          <h3 className="text-lg font-medium text-white mb-2">No Execution Started</h3>
          <p className="text-sm text-slate-400 mb-4">Select a version and test suite, then click "Start Execution"</p>
        </div>
      ) : (
        <>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="flex items-center justify-between text-slate-400 text-sm">
                <span>Status</span>
                <StatusIcon className="w-4 h-4" />
              </div>
              <div className="mt-2 flex items-center gap-2">
                <span className={`px-3 py-1 rounded-full text-xs font-semibold ${STATUS_COLORS[execution.status] || STATUS_COLORS.default}`}>
                  {execution.status}
                </span>
                {running && <Loader2 className="w-4 h-4 text-sky-400 animate-spin" />}
              </div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="flex items-center justify-between text-slate-400 text-sm">
                <span>Stage</span>
                <RotateCcw className="w-4 h-4 text-emerald-400" />
              </div>
              <div className="mt-2 text-lg font-bold text-white">{execution.stage}</div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="flex items-center justify-between text-slate-400 text-sm">
                <span>Tests</span>
                <CheckCircle className="w-4 h-4 text-emerald-400" />
              </div>
              <div className="mt-2 text-lg font-bold text-white">
                {execution.passedTests}/{execution.totalTests} passed
              </div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="flex items-center justify-between text-slate-400 text-sm">
                <span>Duration</span>
                <Loader2 className="w-4 h-4 text-amber-400" />
              </div>
              <div className="mt-2 text-lg font-bold text-white">
                {execution.durationMs ? `${(execution.durationMs / 1000).toFixed(1)}s` : '—'}
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            <div className="lg:col-span-2 space-y-4">
              <div className="rounded-xl border border-slate-800 bg-slate-900/60 overflow-hidden">
                <div className="px-5 py-3 border-b border-slate-800 flex items-center justify-between">
                  <h2 className="font-semibold text-white">Live Execution Logs</h2>
                  <div className="flex items-center gap-2">
                    <button
                      onClick={() => setExpandedLogs(!expandedLogs)}
                      className="px-2 py-1 text-xs text-slate-400 hover:text-white"
                    >
                      {expandedLogs ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
                    </button>
                  </div>
                </div>
                {expandedLogs && (
                  <div className="p-4 max-h-96 overflow-y-auto font-mono text-xs bg-slate-950">
                    {logs.length === 0 ? (
                      <div className="text-slate-500 text-center py-8">Waiting for logs...</div>
                    ) : (
                      <div className="space-y-1">
                        {logs.map((log) => (
                          <div
                            key={log.id}
                            className={`flex gap-2 ${log.stream === 'stderr' ? 'text-rose-300' : 'text-slate-300'}`}
                          >
                            <span className="text-slate-500 shrink-0">[{log.seqNo}]</span>
                            <span className="text-slate-500 shrink-0">{log.stream.toUpperCase()}</span>
                            <span className="truncate">{log.message}</span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>
            </div>

            {results.length > 0 && (
              <div className="rounded-xl border border-slate-800 bg-slate-900/60 overflow-hidden">
                <div className="px-5 py-3 border-b border-slate-800">
                  <h2 className="font-semibold text-white">Test Results</h2>
                </div>
                <div className="overflow-x-auto">
                  <table className="w-full text-sm">
                    <thead>
                      <tr className="text-left text-slate-400 border-b border-slate-800">
                        <th className="p-3">Test</th>
                        <th className="p-3">Status</th>
                        <th className="p-3">Duration</th>
                        <th className="p-3">Error</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-800">
                      {results.map((r) => (
                        <tr key={r.id} className="hover:bg-slate-800/40">
                          <td className="p-3 font-mono text-slate-200">{r.className}#{r.methodName}</td>
                          <td className="p-3">
                            <span className={`px-2 py-1 rounded text-xs font-medium ${
                              r.status === 'PASSED' ? 'bg-emerald-500/20 text-emerald-400' :
                              r.status === 'FAILED' ? 'bg-rose-500/20 text-rose-400' :
                              r.status === 'ERROR' ? 'bg-red-500/20 text-red-400' :
                              'bg-amber-500/20 text-amber-400'
                            }`}>
                              {r.status}
                            </span>
                          </td>
                          <td className="p-3 text-slate-400">{r.durationMs}ms</td>
                          <td className="p-3 text-rose-300 truncate max-w-xs">{r.errorMessage || '-'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            )}
          </div>

          <div className="space-y-4">
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <h3 className="font-semibold text-white mb-4">Execution Controls</h3>
              <div className="space-y-3">
                {running && (
                  <button
                    onClick={cancelExecution}
                    className="w-full py-2.5 rounded-lg bg-rose-500/20 hover:bg-rose-500/30 border border-rose-500/30 text-rose-300 font-medium transition-colors flex items-center justify-center gap-2"
                  >
                    <Square className="w-4 h-4" />
                    Cancel Execution
                  </button>
                )}
                {!running && execution && ['SUCCESS', 'FAILED', 'PARTIAL_SUCCESS', 'CANCELLED', 'COMPILATION_FAILED', 'EXECUTION_ERROR'].includes(execution.status) && (
                  <button
                    onClick={() => { setExecution(null); setLogs([]); setResults([]); }}
                    className="w-full py-2.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 font-medium transition-colors flex items-center justify-center gap-2"
                  >
                    <RotateCcw className="w-4 h-4" />
                    Run Again
                  </button>
                )}
              </div>
            </div>

            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <h3 className="font-semibold text-white mb-4">Summary</h3>
              <div className="space-y-3 text-sm">
                <div className="flex justify-between">
                  <span className="text-slate-400">Total Tests</span>
                  <span className="font-medium text-white">{execution.totalTests}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Passed</span>
                  <span className="font-medium text-emerald-400">{execution.passedTests}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Failed</span>
                  <span className="font-medium text-rose-400">{execution.failedTests}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Errors</span>
                  <span className="font-medium text-red-400">{execution.errorTests}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Skipped</span>
                  <span className="font-medium text-amber-400">{execution.skippedTests}</span>
                </div>
                <div className="flex justify-between border-t border-slate-800 pt-3">
                  <span className="text-slate-400">Exit Code</span>
                  <span className="font-medium text-white">{execution.exitCode ?? '—'}</span>
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  )
}
