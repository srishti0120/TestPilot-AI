import { useEffect, useState } from 'react'
import { AlertTriangle, ChevronDown, ChevronUp, CheckCircle, XCircle, Loader2, Search } from 'lucide-react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import apiClient from '../api/client'
import { useProjectVersion, VersionSelector } from '../context/ProjectVersionContext'

const STATUS_COLORS = {
  KILLED: 'bg-emerald-500/20 text-emerald-400',
  SURVIVED: 'bg-rose-500/20 text-rose-400',
  NO_COVERAGE: 'bg-amber-500/20 text-amber-400',
  TIMED_OUT: 'bg-orange-500/20 text-orange-400',
  MEMORY_ERROR: 'bg-red-500/20 text-red-400',
  RUN_ERROR: 'bg-red-500/20 text-red-400',
  default: 'bg-slate-500/20 text-slate-400',
}

export default function MutationPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const { selectedVersionId, setSelectedVersionId } = useProjectVersion()

  const [executions, setExecutions] = useState([])
  const [selectedExecution, setSelectedExecution] = useState(null)
  const [mutationData, setMutationData] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [filterStatus, setFilterStatus] = useState('')
  const [searchQuery, setSearchQuery] = useState('')
  const [expandedMutants, setExpandedMutants] = useState({})

  const [selectedVersionIdLocal, setSelectedVersionIdLocal] = useState(selectedVersionId || '')

  const executionId = searchParams.get('executionId')

  const fetchExecutions = async () => {
    if (!selectedVersionIdLocal) return
    try {
      const res = await apiClient.get('/executions/versions/' + selectedVersionIdLocal)
      const list = res.data.data || []
      setExecutions(list)
      // Keep a selection only if it belongs to this version; otherwise fall
      // back to the newest execution so switching versions reloads its report.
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

  const fetchMutations = async (execId) => {
    setLoading(true)
    setError('')
    try {
      const res = await apiClient.get('/executions/' + execId + '/mutation')
      setMutationData(res.data.data || null)
      setSelectedExecution(executions.find(e => e.id === execId) || null)
    } catch (err) {
      if (err.response?.status === 404) {
        setError('Mutation data not available. Run tests with mutation testing enabled.')
      } else {
        setError(err.response?.data?.message || 'Failed to load mutation data')
      }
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
      fetchMutations(executionId)
    }
  }, [executionId])

  const handleVersionChange = (vId) => {
    setSelectedVersionIdLocal(vId)
    setSelectedVersionId(vId)
  }

  const handleExecutionChange = (execId) => {
    setSearchParams({ versionId: selectedVersionIdLocal, executionId: execId })
  }

  const formatPercent = (value) => `${value.toFixed(1)}%`

  const getStatusColor = (status) => STATUS_COLORS[status] || 'bg-slate-500/20 text-slate-400'

  const toggleMutant = (mutantId) => {
    setExpandedMutants(prev => ({ ...prev, [mutantId]: !prev[mutantId] }))
  }

  // No version selected - show inline selector
  if (!selectedVersionIdLocal) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Mutation Testing</h1>
          <p className="text-sm text-slate-400">PIT mutation testing results and survival analysis</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="mb-6">
            <h3 className="text-lg font-medium text-white mb-2">Select Project Version</h3>
            <p className="text-sm text-slate-400 mb-4">Choose a project version to view mutation testing results.</p>
            <VersionSelector
              value={selectedVersionIdLocal}
              onChange={handleVersionChange}
            />
          </div>
        </div>
      </div>
    )
  }

  const filteredMutants = mutationData?.survivingMutants?.filter(m => {
    if (filterStatus && m.status !== filterStatus) return false
    if (searchQuery && !m.mutator.toLowerCase().includes(searchQuery.toLowerCase()) &&
        !m.method.toLowerCase().includes(searchQuery.toLowerCase()) &&
        !m.className.toLowerCase().includes(searchQuery.toLowerCase())) return false
    return true
  }) || []

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Mutation Testing</h1>
          <p className="text-sm text-slate-400">PIT mutation testing results and survival analysis</p>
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

      {loading && (
        <div className="min-h-[400px] flex items-center justify-center">
          <div className="text-center text-slate-400">
            <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-sky-500 mx-auto mb-4"></div>
            Loading mutation data...
          </div>
        </div>
      )}

      {!loading && !mutationData && executionId && (
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60 text-center">
          <h3 className="text-lg font-medium text-white mb-2">No Mutation Data</h3>
          <p className="text-sm text-slate-400 mb-6">No mutation report found for this execution.</p>
        </div>
      )}

      {!loading && mutationData && (
        <>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4 mb-6">
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">Total Mutations</div>
              <div className="mt-1 text-3xl font-bold text-white">{mutationData.totalMutations || 0}</div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">Killed</div>
              <div className="mt-1 text-3xl font-bold text-emerald-400">{mutationData.killedMutations || 0}</div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">Survived</div>
              <div className="mt-1 text-3xl font-bold text-rose-400">{mutationData.survivedMutations || 0}</div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">No Coverage</div>
              <div className="mt-1 text-3xl font-bold text-amber-400">{mutationData.noCoverageMutations || 0}</div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">Mutation Score</div>
              <div className="mt-1 text-3xl font-bold text-sky-400">{mutationData.mutationScore ? mutationData.mutationScore.toFixed(1) : '0'}%</div>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            <div className="lg:col-span-2">
              <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
                <div className="flex items-center justify-between mb-4">
                  <h3 className="font-semibold text-white">Surviving Mutants</h3>
                  <div className="flex items-center gap-2">
                    <input
                      type="text"
                      placeholder="Search mutants..."
                      value={searchQuery}
                      onChange={(e) => setSearchQuery(e.target.value)}
                      className="w-64 px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white placeholder-slate-500"
                    />
                    <select
                      value={filterStatus}
                      onChange={(e) => setFilterStatus(e.target.value)}
                      className="px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
                    >
                      <option value="">All Statuses</option>
                      <option value="SURVIVED">Survived</option>
                      <option value="NO_COVERAGE">No Coverage</option>
                      <option value="TIMED_OUT">Timed Out</option>
                      <option value="MEMORY_ERROR">Memory Error</option>
                      <option value="RUN_ERROR">Run Error</option>
                    </select>
                  </div>
                </div>
                <div className="space-y-2 max-h-96 overflow-y-auto">
                  {filteredMutants.length === 0 ? (
                    <div className="text-center text-slate-400 py-8">No surviving mutants found</div>
                  ) : (
                    filteredMutants.map((mutant, idx) => {
                      const expanded = expandedMutants[mutant.id]
                      return (
                        <div key={mutant.id} className="border border-slate-800 rounded-lg bg-slate-950/50">
                          <button
                            onClick={() => toggleMutant(mutant.id)}
                            className="w-full p-3 flex justify-between text-left"
                          >
                            <div className="flex items-center gap-2">
                              <span className="font-mono text-slate-200">{mutant.className}#{mutant.method}</span>
                              <span className={`px-2 py-0.5 rounded text-xs font-medium ${STATUS_COLORS[mutant.status] || 'bg-slate-500/20 text-slate-400'}`}>
                                {mutant.status}
                              </span>
                            </div>
                            {expanded ? <ChevronUp className="w-4 h-4 text-slate-400" /> : <ChevronDown className="w-4 h-4 text-slate-400" />}
                          </button>
                          {expanded && (
                            <div className="px-3 pb-3 border-t border-slate-800 bg-slate-900/30 space-y-2 text-xs">
                              <div className="grid grid-cols-2 gap-2 text-slate-400">
                                <span>Mutator</span>
                                <span className="font-mono text-slate-300">{mutant.mutator}</span>
                                <span>Class</span>
                                <span className="font-mono text-slate-300">{mutant.className}</span>
                                <span>Method</span>
                                <span className="font-mono text-slate-300">{mutant.method}</span>
                                <span>Line</span>
                                <span>{mutant.line}</span>
                              </div>
                              {mutant.description && (
                                <div className="text-slate-300">
                                  <strong>Description:</strong> {mutant.description}
                                </div>
                              )}
                            </div>
                          )}
                        </div>
                      )
                    })
                  )}
                </div>
              </div>
            </div>

            <div>
              <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
                <h3 className="font-semibold text-white mb-4">Mutator Summary</h3>
                <div className="space-y-2 max-h-96 overflow-y-auto">
                  {mutationData.mutatorStats?.map((stat, idx) => (
                    <div key={idx} className="p-3 rounded-lg border border-slate-800 bg-slate-950/50">
                      <div className="flex justify-between">
                        <span className="font-mono text-slate-200">{stat.mutator}</span>
                        <span className="px-2 py-0.5 rounded text-xs font-medium text-emerald-400">
                          {stat.killed} killed
                        </span>
                      </div>
                      <div className="h-2 bg-slate-800 rounded-full overflow-hidden mt-1">
                        <div
                          className="h-full rounded-full bg-emerald-500"
                          style={{ width: `${stat.total === 0 ? 0 : (stat.killed / stat.total) * 100}%` }}
                        />
                      </div>
                      <div className="flex justify-between text-xs text-slate-400 mt-1">
                        <span>Total: {stat.total}</span>
                        <span>Survived: {stat.survived}</span>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  )
}
