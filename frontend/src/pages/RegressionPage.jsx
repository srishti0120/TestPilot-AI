import { useEffect, useState } from 'react'
import { ChevronDown, ChevronUp, AlertTriangle, CheckCircle, XCircle, Loader2, GitCompare, ArrowRight } from 'lucide-react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import apiClient from '../api/client'
import { useProjectVersion, VersionSelector } from '../context/ProjectVersionContext'

const STATUS_COLORS = {
  PASSED: 'bg-emerald-500/20 text-emerald-400',
  FAILED: 'bg-rose-500/20 text-rose-400',
  ERROR: 'bg-red-500/20 text-red-400',
  SKIPPED: 'bg-amber-500/20 text-amber-400',
  REGRESSED: 'bg-rose-500/20 text-rose-400',
  IMPROVED: 'bg-emerald-500/20 text-emerald-400',
  UNCHANGED: 'bg-slate-500/20 text-slate-400',
}

export default function RegressionPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const { versions, selectedVersionId, setSelectedVersionId } = useProjectVersion()

  const [regressionData, setRegressionData] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [expandedItems, setExpandedItems] = useState({})

  const [baseVersionId, setBaseVersionId] = useState('')
  const [targetVersionId, setTargetVersionId] = useState('')

  const runRegression = async () => {
    if (!baseVersionId || !targetVersionId) {
      setError('Please select both base and target versions')
      return
    }
    if (baseVersionId === targetVersionId) {
      setError('Base and target versions must be different')
      return
    }

    setLoading(true)
    setError('')
    try {
      const res = await apiClient.post('/regression', {
        baseVersionId,
        targetVersionId,
      })
      setRegressionData(res.data.data)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to run regression analysis')
    } finally {
      setLoading(false)
    }
  }

  // No versions available - show inline selector
  if ((!versions || versions.length === 0) && !baseVersionId && !targetVersionId) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Regression Testing</h1>
          <p className="text-sm text-slate-400">Compare two project versions to detect regressions</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="mb-6">
            <h3 className="text-lg font-medium text-white mb-2">Select Project Versions</h3>
            <p className="text-sm text-slate-400 mb-4">Choose two project versions to compare.</p>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">Base Version (Previous)</label>
                <VersionSelector
                  value={baseVersionId}
                  onChange={setBaseVersionId}
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">Target Version (Current)</label>
                <VersionSelector
                  value={targetVersionId}
                  onChange={setTargetVersionId}
                />
              </div>
            </div>
            <button
              onClick={runRegression}
              disabled={loading || !baseVersionId || !targetVersionId || baseVersionId === targetVersionId}
              className="px-6 py-2.5 rounded-lg bg-sky-500 hover:bg-sky-400 disabled:opacity-50 text-slate-950 text-sm font-semibold transition-colors"
            >
              {loading ? 'Analyzing...' : 'Run Regression Analysis'}
            </button>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Regression Testing</h1>
          <p className="text-sm text-slate-400">Compare versions to detect test regressions and behavioral changes</p>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-sm">
          {error}
        </div>
      )}

      <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
        <h3 className="font-semibold text-white mb-4">Select Versions to Compare</h3>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mb-4">
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">Base Version (Previous)</label>
            <select
              value={baseVersionId}
              onChange={(e) => setBaseVersionId(e.target.value)}
              className="w-full px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
            >
              <option value="">Select base version</option>
              {versions.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.projectName} - v{v.versionNumber} ({v.analysisStatus})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">Target Version (Current)</label>
            <select
              value={targetVersionId}
              onChange={(e) => setTargetVersionId(e.target.value)}
              className="w-full px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
            >
              <option value="">Select target version</option>
              {versions.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.projectName} - v{v.versionNumber} ({v.analysisStatus})
                </option>
              ))}
            </select>
          </div>
        </div>
        <button
          onClick={runRegression}
          disabled={loading || !baseVersionId || !targetVersionId || baseVersionId === targetVersionId}
          className="px-6 py-2.5 rounded-lg bg-sky-500 hover:bg-sky-400 disabled:opacity-50 text-slate-950 text-sm font-semibold transition-colors"
        >
          {loading ? 'Analyzing...' : 'Run Regression Analysis'}
        </button>
      </div>

      {loading && (
        <div className="min-h-[400px] flex items-center justify-center">
          <div className="text-center text-slate-400">
            <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-sky-500 mx-auto mb-4"></div>
            Running regression analysis...
          </div>
        </div>
      )}

      {!loading && regressionData && (
        <>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-6">
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">Modified Files</div>
              <div className="mt-1 text-3xl font-bold text-white">{regressionData.modifiedFiles?.length || 0}</div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">Added Methods</div>
              <div className="mt-1 text-3xl font-bold text-emerald-400">{regressionData.addedMethods?.length || 0}</div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">Deleted Methods</div>
              <div className="mt-1 text-3xl font-bold text-rose-400">{regressionData.deletedMethods?.length || 0}</div>
            </div>
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
              <div className="text-xs text-slate-400 uppercase tracking-wide">Modified Methods</div>
              <div className="mt-1 text-3xl font-bold text-amber-400">{regressionData.modifiedMethods?.length || 0}</div>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div>
              <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
                <h3 className="font-semibold text-white mb-4">Test Results Comparison</h3>
                <div className="space-y-2 max-h-96 overflow-y-auto">
                  {regressionData.testComparisons?.map((comp, idx) => {
                    const expanded = expandedItems[comp.id]
                    return (
                      <div key={idx} className="border border-slate-800 rounded-lg bg-slate-950/50">
                        <button
                          onClick={() => setExpandedItems(prev => ({ ...prev, [comp.id]: !expanded }))}
                          className="w-full p-3 flex justify-between text-left"
                        >
                          <div className="flex items-center gap-2">
                            <span className="font-mono text-slate-200">{comp.className}#{comp.methodName}</span>
                            <span className={`px-2 py-0.5 rounded text-xs font-medium ${STATUS_COLORS[comp.status] || 'bg-slate-500/20 text-slate-400'}`}>
                              {comp.status}
                            </span>
                          </div>
                          {expanded ? <ChevronUp className="w-4 h-4 text-slate-400" /> : <ChevronDown className="w-4 h-4 text-slate-400" />}
                        </button>
                        {expanded && (
                          <div className="px-3 pb-3 border-t border-slate-800 bg-slate-900/30 space-y-2 text-xs">
                            <div className="grid grid-cols-2 gap-2 text-slate-400">
                              <span>Base</span>
                              <span className={STATUS_COLORS[comp.baseStatus] || ''}>{comp.baseStatus}</span>
                              <span>Target</span>
                              <span className={STATUS_COLORS[comp.targetStatus] || ''}>{comp.targetStatus}</span>
                              <span>Base Duration</span>
                              <span>{comp.baseDurationMs}ms</span>
                              <span>Target Duration</span>
                              <span>{comp.targetDurationMs}ms</span>
                            </div>
                            {comp.error && (
                              <div className="text-rose-300 mt-2">
                                <strong>Error:</strong> {comp.error}
                              </div>
                            )}
                          </div>
                        )}
                      </div>
                    )
                  })}
                </div>
              </div>
            </div>

            <div>
              <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
                <h3 className="font-semibold text-white mb-4">Code Changes</h3>
                <div className="space-y-3 max-h-96 overflow-y-auto">
                  {regressionData.codeChanges?.map((change, idx) => (
                    <div key={idx} className="p-3 rounded-lg border border-slate-800 bg-slate-950/50">
                      <div className="flex items-center gap-2 mb-1">
                        <span className={`px-2 py-0.5 rounded text-xs font-medium ${change.type === 'ADDED' ? 'bg-emerald-500/20 text-emerald-400' : change.type === 'DELETED' ? 'bg-rose-500/20 text-rose-400' : 'bg-amber-500/20 text-amber-400'}`}>
                          {change.type}
                        </span>
                        <span className="font-mono text-slate-200">{change.className}</span>
                      </div>
                      <div className="text-xs text-slate-400">{change.methodName}</div>
                      {change.signature && (
                        <div className="mt-1 font-mono text-slate-400">{change.signature}</div>
                      )}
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
