import { useEffect, useState } from 'react'
import { ChevronDown, ChevronUp, AlertTriangle, Zap, GitBranch, Code2, Search, ArrowRight } from 'lucide-react'
import { useNavigate, useParams } from 'react-router-dom'
import apiClient from '../api/client'
import { useProjectVersion, VersionSelector } from '../context/ProjectVersionContext'

const RISK_COLORS = {
  CRITICAL: 'bg-rose-500/20 text-rose-400 border-rose-500/30',
  HIGH: 'bg-orange-500/20 text-orange-400 border-orange-500/30',
  MEDIUM: 'bg-amber-500/20 text-amber-400 border-amber-500/30',
  LOW: 'bg-emerald-500/20 text-emerald-400 border-emerald-500/30'
}

const KIND_ICONS = {
  CLASS: Code2,
  INTERFACE: GitBranch,
  ENUM: Zap,
  RECORD: Search
}

export default function AnalysisPage() {
  const { versionId: routeVersionId } = useParams()
  const navigate = useNavigate()
  const { versions, selectedVersionId, setSelectedVersionId, loading: versionsLoading } = useProjectVersion()
  const [analysis, setAnalysis] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [expandedClasses, setExpandedClasses] = useState({})
  const [triggerAnalysis, setTriggerAnalysis] = useState(false)
  const [selectedVersionIdLocal, setSelectedVersionIdLocal] = useState(routeVersionId || selectedVersionId || '')

  const fetchAnalysis = async () => {
    if (!selectedVersionIdLocal) return
    setLoading(true)
    try {
      const res = await apiClient.get(`/analysis/versions/${selectedVersionIdLocal}`)
      setAnalysis(res.data.data)
    } catch (err) {
      if (err.response?.status === 404 || err.response?.data?.message?.includes('not analyzed')) {
        setTriggerAnalysis(true)
      } else {
        setError(err.response?.data?.message || 'Failed to load analysis')
      }
    } finally {
      setLoading(false)
    }
  }

  const runAnalysis = async () => {
    setError('')
    setLoading(true)
    try {
      const res = await apiClient.post(`/analysis/versions/${selectedVersionIdLocal}`)
      setAnalysis(res.data.data)
      setTriggerAnalysis(false)
    } catch (err) {
      setError(err.response?.data?.message || 'Analysis failed')
    } finally {
      setLoading(false)
    }
  }

  const goToGeneration = () => {
    navigate(`/generate?versionId=${selectedVersionIdLocal}`)
  }

  const handleVersionChange = (vId) => {
    setSelectedVersionIdLocal(vId)
    setSelectedVersionId(vId)
  }

  useEffect(() => {
    if (routeVersionId && routeVersionId !== selectedVersionIdLocal) {
      setSelectedVersionIdLocal(routeVersionId)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [routeVersionId])

  // Adopt a version chosen elsewhere (context/URL) when this page mounts empty.
  useEffect(() => {
    if (!selectedVersionIdLocal && selectedVersionId) {
      setSelectedVersionIdLocal(selectedVersionId)
    }
  }, [selectedVersionId])

  useEffect(() => {
    fetchAnalysis()
  }, [selectedVersionIdLocal])

  const toggleClass = (classId) => {
    setExpandedClasses(prev => ({ ...prev, [classId]: !prev[classId] }))
  }

  // No version selected - show inline selector
  if (!selectedVersionIdLocal) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Code Analysis</h1>
          <p className="text-sm text-slate-400">AST extraction, complexity metrics, and risk scoring</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="mb-6">
            <h3 className="text-lg font-medium text-white mb-2">Select Project Version</h3>
            <p className="text-sm text-slate-400 mb-4">Choose a project version to analyze.</p>
            <VersionSelector
              value={selectedVersionIdLocal}
              onChange={handleVersionChange}
            />
          </div>
          {selectedVersionIdLocal && (
            <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60 text-center">
              <AlertTriangle className="w-12 h-12 text-amber-400 mx-auto mb-4" />
              <h3 className="text-lg font-medium text-white mb-2">Analysis Not Run</h3>
              <p className="text-sm text-slate-400 mb-6">This project version hasn't been analyzed yet. Click below to run JavaParser AST analysis.</p>
              <button
                onClick={runAnalysis}
                disabled={loading}
                className="px-6 py-3 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold transition-colors"
              >
                {loading ? 'Analyzing...' : 'Run Analysis'}
              </button>
            </div>
          )}
        </div>
      </div>
    )
  }

  if (loading) {
    return (
      <div className="min-h-[400px] flex items-center justify-center">
        <div className="text-center text-slate-400">
          <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-sky-500 mx-auto mb-4"></div>
          Loading analysis...
        </div>
      </div>
    )
  }

  if (triggerAnalysis) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Code Analysis</h1>
          <p className="text-sm text-slate-400">AST extraction, complexity metrics, and risk scoring</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60 text-center">
          <AlertTriangle className="w-12 h-12 text-amber-400 mx-auto mb-4" />
          <h3 className="text-lg font-medium text-white mb-2">Analysis Not Run</h3>
          <p className="text-sm text-slate-400 mb-6">This project version hasn't been analyzed yet. Click below to run JavaParser AST analysis.</p>
          <button
            onClick={runAnalysis}
            disabled={loading}
            className="px-6 py-3 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold transition-colors"
          >
            {loading ? 'Analyzing...' : 'Run Analysis'}
          </button>
        </div>
      </div>
    )
  }

  if (!analysis && !error) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Code Analysis</h1>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60 text-center">
          <h3 className="text-lg font-medium text-white mb-2">No Analysis Data</h3>
          <p className="text-sm text-slate-400 mb-6">This project version has no analysis results yet.</p>
          <button
            onClick={runAnalysis}
            disabled={loading}
            className="px-6 py-3 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold transition-colors"
          >
            {loading ? 'Analyzing...' : 'Run Analysis'}
          </button>
        </div>
      </div>
    )
  }

  if (error && !analysis) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Code Analysis</h1>
        </div>
        <div className="p-8 rounded-xl border border-rose-500/30 bg-rose-500/10 text-center">
          <AlertTriangle className="w-12 h-12 text-rose-400 mx-auto mb-4" />
          <h3 className="text-lg font-medium text-rose-300 mb-2">Failed to Load Analysis</h3>
          <p className="text-sm text-slate-400 mb-4">{error}</p>
          <button
            onClick={fetchAnalysis}
            className="px-4 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-sm transition-colors"
          >
            Retry
          </button>
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Code Analysis</h1>
          <p className="text-sm text-slate-400">JavaParser AST extraction with complexity metrics and risk scoring</p>
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={goToGeneration}
            disabled={!analysis}
            className="px-4 py-2 rounded-lg bg-sky-500 hover:bg-sky-400 disabled:opacity-50 text-slate-950 text-sm font-semibold transition-colors"
          >
            Generate Tests →
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="flex items-center justify-between text-slate-400 text-sm">
            <span>Total Classes</span>
            <Code2 className="w-4 h-4 text-sky-400" />
          </div>
          <div className="mt-2 text-3xl font-bold text-white">{analysis.totalClasses}</div>
        </div>
        <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="flex items-center justify-between text-slate-400 text-sm">
            <span>Interfaces</span>
            <GitBranch className="w-4 h-4 text-purple-400" />
          </div>
          <div className="mt-2 text-3xl font-bold text-white">{analysis.totalInterfaces}</div>
        </div>
        <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="flex items-center justify-between text-slate-400 text-sm">
            <span>Methods</span>
            <Zap className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="mt-2 text-3xl font-bold text-white">{analysis.totalMethods}</div>
        </div>
        <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="flex items-center justify-between text-slate-400 text-sm">
            <span>Max Complexity</span>
            <AlertTriangle className="w-4 h-4 text-rose-400" />
          </div>
          <div className="mt-2 text-3xl font-bold text-white">{analysis.maxComplexity}</div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 space-y-4">
          <div className="rounded-xl border border-slate-800 bg-slate-900/60 overflow-hidden">
            <div className="px-5 py-3 border-b border-slate-800 flex items-center justify-between">
              <h2 className="font-semibold text-white">Classes & Methods</h2>
              <span className="text-xs text-slate-400">{(analysis.averageComplexity ?? 0).toFixed(2)} avg complexity</span>
            </div>
            <div className="divide-y divide-slate-800">
              {(analysis.classes || []).map((cls) => {
                const expanded = expandedClasses[cls.id]
                const KindIcon = KIND_ICONS[cls.kind] || Code2
                return (
                  <div key={cls.id} className="overflow-hidden">
                    <button
                      onClick={() => toggleClass(cls.id)}
                      className="w-full px-5 py-4 flex items-center justify-between hover:bg-slate-800/40 text-left"
                    >
                      <div className="flex items-center gap-3">
                        <KindIcon className="w-5 h-5 text-sky-400" />
                        <div>
                          <div className="font-medium text-white">{cls.className}</div>
                          <div className="text-xs text-slate-400">{cls.fqcn}</div>
                        </div>
                      </div>
                      <div className="flex items-center gap-3">
                        <span className={`px-2 py-1 rounded text-xs font-medium ${RISK_COLORS[cls.riskLevel] || 'bg-slate-500/20 text-slate-400'}`}>
                          {cls.riskLevel}
                        </span>
                        <span className="text-xs text-slate-400">{cls.methodCount} methods</span>
                        <span className="text-xs text-slate-400">{cls.totalComplexity} complexity</span>
                        {expanded ? <ChevronUp className="w-4 h-4 text-slate-400" /> : <ChevronDown className="w-4 h-4 text-slate-400" />}
                      </div>
                    </button>
                    {expanded && (
                      <div className="px-5 pb-4 border-t border-slate-800 bg-slate-950/30 space-y-2">
                        {cls.methods.map((method) => (
                          <div key={method.id} className="px-3 py-2 rounded-lg bg-slate-900 border border-slate-800 text-xs">
                            <div className="flex items-center justify-between">
                              <span className="font-mono text-slate-200">{method.methodName}{method.constructor ? ' (constructor)' : ''}</span>
                              <div className="flex items-center gap-2">
                                <span className={`px-1.5 py-0.5 rounded text-[10px] font-medium ${RISK_COLORS[method.riskLevel] || 'bg-slate-500/20 text-slate-400'}`}>
                                  {method.riskLevel}
                                </span>
                                <span className="px-1.5 py-0.5 rounded text-[10px] bg-slate-800 text-slate-400">
                                  CC: {method.cyclomaticComplexity}
                                </span>
                                <span className="px-1.5 py-0.5 rounded text-[10px] bg-slate-800 text-slate-400">
                                  Branches: {method.branchCount}
                                </span>
                                {method.loopCount > 0 && (
                                  <span className="px-1.5 py-0.5 rounded text-[10px] bg-amber-500/20 text-amber-400">
                                    Loops: {method.loopCount}
                                </span>
                                )}
                                {method.exceptionBlockCount > 0 && (
                                  <span className="px-1.5 py-0.5 rounded text-[10px] bg-rose-500/20 text-rose-400">
                                    Exceptions: {method.exceptionBlockCount}
                                  </span>
                                )}
                              </div>
                            </div>
                            <div className="text-slate-500 truncate mt-1 font-mono">
                              {method.signature}
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                )
              })}
            </div>
          </div>
        </div>

        <div className="space-y-4">
          <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
            <h3 className="font-semibold text-white mb-4">Risk Findings</h3>
            {(analysis.testingRisks?.length ?? 0) === 0 ? (
              <div className="text-center text-slate-400 py-4">No high-risk findings detected</div>
            ) : (
              <div className="space-y-2 max-h-64 overflow-y-auto">
                {analysis.testingRisks.map((risk, idx) => (
                  <div key={idx} className="p-3 rounded-lg border bg-slate-950/50" style={{ borderColor: risk.riskLevel === 'CRITICAL' ? 'rgba(251,113,113,0.3)' : risk.riskLevel === 'HIGH' ? 'rgba(249,168,37,0.3)' : 'rgba(250,204,21,0.3)' }}>
                    <div className="flex items-center justify-between">
                      <div>
                        <div className="font-medium text-white">{risk.classFqcn} → {risk.methodName}</div>
                        <div className="text-xs text-slate-400 mt-0.5">{risk.riskFactors?.join(', ')}</div>
                      </div>
                      <span className={`px-2 py-1 rounded text-xs font-medium ${RISK_COLORS[risk.riskLevel] || 'bg-slate-500/20 text-slate-400'}`}>
                        {risk.riskLevel}
                      </span>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5">
            <h3 className="font-semibold text-white mb-4">Dependencies</h3>
            <div className="space-y-2 max-h-64 overflow-y-auto">
              {(analysis.classes || []).flatMap(c => c.dependencies || []).filter((d, i, arr) => arr.indexOf(d) === i).map((dep, idx) => (
                <div key={idx} className="px-3 py-2 rounded-lg bg-slate-900 border border-slate-800 text-sm font-mono text-slate-300">
                  {dep}
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}
