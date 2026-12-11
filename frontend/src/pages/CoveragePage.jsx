import { useEffect, useState } from 'react'
import { ChevronDown, ChevronUp } from 'lucide-react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import apiClient from '../api/client'
import { useProjectVersion, VersionSelector } from '../context/ProjectVersionContext'

const COVERAGE_COLORS = {
  line: '#38bdf8',
  branch: '#fbbf24',
  method: '#34d399',
  class: '#f87171',
  instruction: '#a855f7',
}

export default function CoveragePage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const { selectedVersionId, setSelectedVersionId } = useProjectVersion()

  const [executions, setExecutions] = useState([])
  const [selectedExecution, setSelectedExecution] = useState(null)
  const [coverageData, setCoverageData] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [expandedClasses, setExpandedClasses] = useState({})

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

  const fetchCoverage = async (execId) => {
    setLoading(true)
    setError('')
    try {
      const res = await apiClient.get('/executions/' + execId + '/coverage')
      setCoverageData(res.data.data || null)
      setSelectedExecution(executions.find(e => e.id === execId) || null)
    } catch (err) {
      if (err.response?.status === 404) {
        setError('Coverage data not available for this execution. Run tests with coverage enabled.')
      } else {
        setError(err.response?.data?.message || 'Failed to load coverage')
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
      fetchCoverage(executionId)
    }
  }, [executionId])

  const handleVersionChange = (vId) => {
    setSelectedVersionIdLocal(vId)
    setSelectedVersionId(vId)
  }

  const handleExecutionChange = (execId) => {
    setSearchParams({ versionId: selectedVersionIdLocal, executionId: execId })
  }

  const formatPercent = (covered, total) => {
    if (total === 0) return '0%'
    return `${((covered / total) * 100).toFixed(1)}%`
  }

  const getColor = (covered, total) => {
    const pct = total === 0 ? 0 : (covered / total) * 100
    if (pct >= 80) return 'text-emerald-400'
    if (pct >= 60) return 'text-amber-400'
    return 'text-rose-400'
  }

  // No version selected - show inline selector
  if (!selectedVersionIdLocal) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Code Coverage</h1>
          <p className="text-sm text-slate-400">JaCoCo coverage analysis from test executions</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="mb-6">
            <h3 className="text-lg font-medium text-white mb-2">Select Project Version</h3>
            <p className="text-sm text-slate-400 mb-4">Choose a project version to view coverage.</p>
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
          <h1 className="text-2xl font-bold text-white">Code Coverage</h1>
          <p className="text-sm text-slate-400">JaCoCo coverage analysis from test executions</p>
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
            Loading coverage data...
          </div>
        </div>
      )}

      {!loading && !coverageData && executionId && (
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60 text-center">
          <h3 className="text-lg font-medium text-white mb-2">No Coverage Data</h3>
          <p className="text-sm text-slate-400 mb-6">No coverage report found for this execution.</p>
        </div>
      )}

      {!loading && coverageData && (
        <>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4 mb-6">
            {[
              { label: 'Line', covered: coverageData.lineCovered, total: coverageData.lineTotal, color: COVERAGE_COLORS.line },
              { label: 'Branch', covered: coverageData.branchCovered, total: coverageData.branchTotal, color: COVERAGE_COLORS.branch },
              { label: 'Method', covered: coverageData.methodCovered, total: coverageData.methodTotal, color: COVERAGE_COLORS.method },
              { label: 'Class', covered: coverageData.classCovered, total: coverageData.classTotal, color: COVERAGE_COLORS.class },
              { label: 'Instruction', covered: coverageData.instructionCovered, total: coverageData.instructionTotal, color: COVERAGE_COLORS.instruction },
            ].map(({ label, covered, total, color }) => (
              <div key={label} className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
                <div className="text-xs text-slate-400 uppercase tracking-wide">{label}</div>
                <div className="mt-1 text-3xl font-bold" style={{ color: getColor(covered, total) }}>
                  {formatPercent(covered, total)}
                </div>
                <div className="mt-2 text-xs text-slate-400">{covered} / {total}</div>
              </div>
            ))}
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            <div className="lg:col-span-2">
              <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
                <h3 className="font-semibold text-white mb-4">Coverage by Package</h3>
                <div className="space-y-3 max-h-96 overflow-y-auto">
                  {coverageData.packages?.map((pkg, idx) => (
                    <div key={idx} className="p-3 rounded-lg border border-slate-800 bg-slate-950/50">
                      <div className="flex justify-between">
                        <span className="font-mono text-slate-200">{pkg.name}</span>
                        <span className={`${getColor(pkg.lineCovered, pkg.lineTotal)} font-medium`}>
                          {formatPercent(pkg.lineCovered, pkg.lineTotal)}
                        </span>
                      </div>
                      <div className="h-2 bg-slate-800 rounded-full overflow-hidden mt-1">
                        <div
                          className="h-full rounded-full"
                          style={{
                            width: `${pkg.lineTotal === 0 ? 0 : (pkg.lineCovered / pkg.lineTotal) * 100}%`,
                            backgroundColor: COVERAGE_COLORS.line,
                          }}
                        />
                      </div>
                      <div className="flex justify-between text-xs text-slate-400 mt-1">
                        <span>Branch: {formatPercent(pkg.branchCovered, pkg.branchTotal)}</span>
                        <span>Method: {formatPercent(pkg.methodCovered, pkg.methodTotal)}</span>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            <div>
              <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
                <h3 className="font-semibold text-white mb-4">Class Coverage</h3>
                <div className="space-y-2 max-h-96 overflow-y-auto">
                  {coverageData.classes?.map((cls, idx) => {
                    const expanded = expandedClasses[cls.id]
                    return (
                      <div key={idx} className="border border-slate-800 rounded-lg bg-slate-950/50">
                        <button
                          onClick={() => setExpandedClasses(prev => ({ ...prev, [cls.id]: !expanded }))}
                          className="w-full p-3 flex justify-between text-left"
                        >
                          <div className="flex items-center gap-2">
                            <span className="font-mono text-slate-200">{cls.name}</span>
                            <span className={`px-2 py-0.5 rounded text-xs font-medium ${getColor(cls.lineCovered, cls.lineTotal)}`}>
                              {formatPercent(cls.lineCovered, cls.lineTotal)}
                            </span>
                          </div>
                          {expanded ? <ChevronUp className="w-4 h-4 text-slate-400" /> : <ChevronDown className="w-4 h-4 text-slate-400" />}
                        </button>
                        {expanded && (
                          <div className="px-3 pb-3 border-t border-slate-800 bg-slate-900/30 space-y-2 text-xs">
                            <div className="grid grid-cols-2 gap-2 text-slate-400">
                              <span>Lines</span>
                              <span className={getColor(cls.lineCovered, cls.lineTotal)}>{formatPercent(cls.lineCovered, cls.lineTotal)}</span>
                              <span>Branches</span>
                              <span className={getColor(cls.branchCovered, cls.branchTotal)}>{formatPercent(cls.branchCovered, cls.branchTotal)}</span>
                              <span>Methods</span>
                              <span className={getColor(cls.methodCovered, cls.methodTotal)}>{formatPercent(cls.methodCovered, cls.methodTotal)}</span>
                              <span>Instructions</span>
                              <span className={getColor(cls.instructionCovered, cls.instructionTotal)}>{formatPercent(cls.instructionCovered, cls.instructionTotal)}</span>
                            </div>
                          </div>
                        )}
                      </div>
                    )
                  })}
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  )
}
