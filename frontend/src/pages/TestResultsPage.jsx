import { Fragment, useEffect, useState } from 'react'
import { ChevronDown, ChevronUp } from 'lucide-react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import apiClient from '../api/client'
import { useProjectVersion, VersionSelector } from '../context/ProjectVersionContext'

const STATUS_COLORS = {
  PASSED: 'bg-emerald-500/20 text-emerald-400',
  FAILED: 'bg-rose-500/20 text-rose-400',
  ERROR: 'bg-red-500/20 text-red-400',
  SKIPPED: 'bg-amber-500/20 text-amber-400',
}

export default function TestResultsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const { selectedVersionId, setSelectedVersionId, loading: versionsLoading } = useProjectVersion()

  const [executions, setExecutions] = useState([])
  const [selectedExecution, setSelectedExecution] = useState(null)
  const [results, setResults] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [filterStatus, setFilterStatus] = useState('')
  const [searchQuery, setSearchQuery] = useState('')
  const [expandedResults, setExpandedResults] = useState({})

  const [selectedVersionIdLocal, setSelectedVersionIdLocal] = useState(selectedVersionId || '')

  const executionId = searchParams.get('executionId')

  const fetchExecutions = async () => {
    if (!selectedVersionIdLocal) return
    setLoading(true)
    try {
      const res = await apiClient.get('/executions/versions/' + selectedVersionIdLocal)
      const list = res.data.data || []
      setExecutions(list)
      // Keep a selection only if it belongs to this version; otherwise fall
      // back to the newest execution so switching versions reloads its results.
      const stillValid = executionId && list.some(e => e.id === executionId)
      if (list.length > 0 && !stillValid) {
        setSearchParams({ versionId: selectedVersionIdLocal, executionId: list[0].id })
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load executions')
    } finally {
      setLoading(false)
    }
  }

  const fetchResults = async (execId) => {
    setLoading(true)
    try {
      const res = await apiClient.get('/executions/' + execId + '/results')
      setResults(res.data.data || [])
      setSelectedExecution(executions.find(e => e.id === execId) || null)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load results')
    } finally {
      setLoading(false)
    }
  }

  // Adopt a version chosen elsewhere (context/URL) when this page mounts empty.
  useEffect(() => {
    if (!selectedVersionIdLocal && selectedVersionId) {
      setSelectedVersionIdLocal(selectedVersionId)
    }
  }, [selectedVersionId])

  useEffect(() => {
    fetchExecutions()
  }, [selectedVersionIdLocal])

  useEffect(() => {
    if (executionId) {
      fetchResults(executionId)
    }
  }, [executionId])

  const handleVersionChange = (vId) => {
    setSelectedVersionIdLocal(vId)
    setSelectedVersionId(vId)
  }

  const handleExecutionChange = (execId) => {
    setSearchParams({ versionId: selectedVersionIdLocal, executionId: execId })
  }

  const filteredResults = results.filter(r => {
    if (filterStatus && r.status !== filterStatus) return false
    if (searchQuery && !r.methodName.toLowerCase().includes(searchQuery.toLowerCase()) &&
        !r.className.toLowerCase().includes(searchQuery.toLowerCase())) return false
    return true
  })

  const toggleResult = (resultId) => {
    setExpandedResults(prev => ({ ...prev, [resultId]: !prev[resultId] }))
  }

  // No version selected - show inline selector
  if (!selectedVersionIdLocal) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Test Results</h1>
          <p className="text-sm text-slate-400">View test execution results and failure analysis</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="mb-6">
            <h3 className="text-lg font-medium text-white mb-2">Select Project Version</h3>
            <p className="text-sm text-slate-400 mb-4">Choose a project version to view test results.</p>
            <VersionSelector
              value={selectedVersionIdLocal}
              onChange={handleVersionChange}
            />
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Test Results</h1>
          <p className="text-sm text-slate-400">View test execution results and failure analysis</p>
        </div>
        <div className="flex items-center gap-2">
          <select
            value={executionId || ''}
            onChange={(e) => handleExecutionChange(e.target.value)}
            className="px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
          >
            <option value="">Select Execution</option>
            {executions.map((exec) => (
              <option key={exec.id} value={exec.id}>
                {exec.id.slice(0, 8)} - {exec.status} - {exec.totalTests} tests
              </option>
            ))}
          </select>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-sm">
          {error}
        </div>
      )}

      {loading && !results.length && (
        <div className="min-h-[400px] flex items-center justify-center">
          <div className="text-center text-slate-400">
            <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-sky-500 mx-auto mb-4"></div>
            Loading results...
          </div>
        </div>
      )}

      {!loading && results.length === 0 && executionId && (
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60 text-center">
          <div className="text-center">
            <h3 className="text-lg font-medium text-white mb-2">No Test Results</h3>
            <p className="text-sm text-slate-400 mb-6">This execution has no test results yet.</p>
          </div>
        </div>
      )}

      {!loading && results.length > 0 && (
        <>
          <div className="flex flex-wrap gap-4 mb-4">
            <div className="flex-1 max-w-md">
              <input
                type="text"
                placeholder="Search tests..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="w-full px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white placeholder-slate-500"
              />
            </div>
            <select
              value={filterStatus}
              onChange={(e) => setFilterStatus(e.target.value)}
              className="px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
            >
              <option value="">All Statuses</option>
              <option value="PASSED">Passed</option>
              <option value="FAILED">Failed</option>
              <option value="ERROR">Error</option>
              <option value="SKIPPED">Skipped</option>
            </select>
          </div>

          <div className="rounded-xl border border-slate-800 bg-slate-900/60 overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-left text-slate-400 border-b border-slate-800">
                    <th className="p-3">Test</th>
                    <th className="p-3">Status</th>
                    <th className="p-3">Duration</th>
                    <th className="p-3">Error</th>
                    <th className="p-3">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800">
                  {filteredResults.map((r) => {
                    const expanded = expandedResults[r.id]
                    return (
                      <Fragment key={r.id}>
                        <tr className="hover:bg-slate-800/40">
                          <td className="p-3 font-mono text-slate-200">{r.className}#{r.methodName}</td>
                          <td className="p-3">
                            <span className={`px-2 py-1 rounded text-xs font-medium ${STATUS_COLORS[r.status] || 'bg-slate-500/20 text-slate-400'}`}>
                              {r.status}
                            </span>
                          </td>
                          <td className="p-3 text-slate-400">{r.durationMs}ms</td>
                          <td className="p-3 text-rose-300 truncate max-w-xs">{r.errorMessage || '-'}</td>
                          <td className="p-3">
                            <button
                              onClick={() => toggleResult(r.id)}
                              className="px-2 py-1 text-xs text-sky-400 hover:text-sky-300"
                            >
                              {expanded ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
                            </button>
                          </td>
                        </tr>
                        {expanded && (
                          <tr className="bg-slate-950">
                            <td colSpan={5} className="p-4">
                              <div className="space-y-2 text-xs">
                                <div className="font-mono text-slate-300">{r.className}#{r.methodName}</div>
                                {r.errorType && (
                                  <div className="text-rose-300"><strong>Exception:</strong> {r.errorType}</div>
                                )}
                                {r.errorMessage && (
                                  <div className="text-rose-300"><strong>Message:</strong> {r.errorMessage}</div>
                                )}
                                {r.stackTrace && (
                                  <details className="text-slate-400">
                                    <summary className="cursor-pointer">Stack Trace</summary>
                                    <pre className="mt-2 p-3 bg-slate-900 rounded font-mono whitespace-pre-wrap">{r.stackTrace}</pre>
                                  </details>
                                )}
                              </div>
                            </td>
                          </tr>
                        )}
                      </Fragment>
                    )
                  })}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </div>
  )
}
