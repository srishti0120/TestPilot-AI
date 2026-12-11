import { useEffect, useState } from 'react'
import { Play, RefreshCw, Code, FileText, ChevronDown, ChevronUp, CheckCircle, AlertCircle, XCircle, Loader2, Download, Edit2, Trash2, ArrowRight } from 'lucide-react'
import { useNavigate, useParams } from 'react-router-dom'
import apiClient from '../api/client'
import { useProjectVersion, VersionSelector } from '../context/ProjectVersionContext'

const MODE_LABELS = {
  RULE_BASED: 'Rule-Based',
  AI: 'AI-Generated',
  HYBRID: 'Hybrid (AI + Rules)',
  RULE_BASED_FALLBACK: 'Rule-Based (AI Fallback)'
}

const MODE_COLORS = {
  RULE_BASED: 'bg-blue-500/20 text-blue-400',
  AI: 'bg-purple-500/20 text-purple-400',
  HYBRID: 'bg-emerald-500/20 text-emerald-400',
  RULE_BASED_FALLBACK: 'bg-amber-500/20 text-amber-400'
}

export default function TestGenerationPage() {
  const { versionId: routeVersionId } = useParams()
  const navigate = useNavigate()
  const { versions, selectedVersionId, setSelectedVersionId, loading: versionsLoading } = useProjectVersion()
  const [analysis, setAnalysis] = useState(null)
  const [suites, setSuites] = useState([])
  const [generating, setGenerating] = useState(false)
  const [selectedMode, setSelectedMode] = useState('HYBRID')
  const [compileCheck, setCompileCheck] = useState(true)
  const [error, setError] = useState('')
  const [expandedSuites, setExpandedSuites] = useState({})
  const [selectedVersionIdLocal, setSelectedVersionIdLocal] = useState(routeVersionId || selectedVersionId || '')

  const fetchAnalysis = async () => {
    if (!selectedVersionIdLocal) return
    try {
      const res = await apiClient.get(`/analysis/versions/${selectedVersionIdLocal}`)
      setAnalysis(res.data.data)
    } catch (err) {
      console.error('Failed to fetch analysis:', err)
    }
  }

  const fetchSuites = async () => {
    if (!selectedVersionIdLocal) return
    try {
      const res = await apiClient.get(`/generation/versions/${selectedVersionIdLocal}/suites`)
      setSuites(res.data.data || [])
    } catch (err) {
      console.error('Failed to fetch suites:', err)
    }
  }

  const generateTests = async () => {
    if (!selectedVersionIdLocal) return
    setError('')
    setGenerating(true)
    try {
      await apiClient.post(`/generation/versions/${selectedVersionIdLocal}`, {
        mode: selectedMode,
        compileCheck,
        classFqcn: ''
      })
      await fetchSuites()
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to generate tests')
    } finally {
      setGenerating(false)
    }
  }

  const regenerateSuite = async (suiteId) => {
    if (!selectedVersionIdLocal) return
    setGenerating(true)
    try {
      await apiClient.post(`/generation/versions/${selectedVersionIdLocal}`, {
        mode: selectedMode,
        compileCheck,
        classFqcn: suites.find(s => s.id === suiteId)?.targetClassFqcn || ''
      })
      await fetchSuites()
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to regenerate tests')
    } finally {
      setGenerating(false)
    }
  }

  const deleteSuite = async (suiteId) => {
    try {
      await apiClient.delete(`/generation/suites/${suiteId}`)
      await fetchSuites()
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to delete suite')
    }
  }

  const goToExecution = (suiteId) => {
    navigate(`/executions?versionId=${selectedVersionIdLocal}&suiteId=${suiteId}`)
  }

  const toggleSuite = (suiteId) => {
    setExpandedSuites(prev => ({ ...prev, [suiteId]: !prev[suiteId] }))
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
    fetchSuites()
  }, [selectedVersionIdLocal])

  // No version selected - show inline selector
  if (!selectedVersionIdLocal) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Test Generation</h1>
          <p className="text-sm text-slate-400">Generate JUnit 5 tests using rule-based, AI, or hybrid strategies</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="mb-6">
            <h3 className="text-lg font-medium text-white mb-2">Select Project Version</h3>
            <p className="text-sm text-slate-400 mb-4">Choose a project version to generate tests for.</p>
            <VersionSelector
              value={selectedVersionIdLocal}
              onChange={handleVersionChange}
            />
          </div>
          {selectedVersionIdLocal && (
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60 space-y-3">
              <h3 className="font-semibold text-white">Analysis Summary</h3>
              <div className="grid grid-cols-2 gap-3 text-sm">
                <div className="p-3 rounded-lg bg-slate-950/50">
                  <div className="text-slate-400">Classes</div>
                  <div className="text-2xl font-bold text-white">{(analysis?.totalClasses ?? 0) + (analysis?.totalInterfaces ?? 0)}</div>
                </div>
                <div className="p-3 rounded-lg bg-slate-950/50">
                  <div className="text-slate-400">Methods</div>
                  <div className="text-2xl font-bold text-white">{analysis?.totalMethods || 0}</div>
                </div>
                <div className="p-3 rounded-lg bg-slate-950/50">
                  <div className="text-slate-400">Max Complexity</div>
                  <div className="text-2xl font-bold text-white">{analysis?.maxComplexity || 0}</div>
                </div>
                <div className="p-3 rounded-lg bg-slate-950/50">
                  <div className="text-slate-400">High Risk</div>
                  <div className="text-2xl font-bold text-rose-400">{analysis?.highRiskMethodCount || 0}</div>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Test Generation</h1>
          <p className="text-sm text-slate-400">Generate JUnit 5 tests using rule-based, AI, or hybrid strategies</p>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-sm">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-1 space-y-4">
          <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60 space-y-4">
            <h3 className="font-semibold text-white">Generation Settings</h3>
            <div>
              <label className="block text-xs font-medium text-slate-300 mb-1">Strategy</label>
              <select
                value={selectedMode}
                onChange={(e) => setSelectedMode(e.target.value)}
                className="w-full px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
              >
                <option value="HYBRID">Hybrid (AI + Rules)</option>
                <option value="RULE_BASED">Rule-Based Only</option>
                <option value="AI">AI Only</option>
              </select>
            </div>
            <div>
              <label className="flex items-center gap-2 text-sm text-slate-300">
                <input
                  type="checkbox"
                  checked={compileCheck}
                  onChange={(e) => setCompileCheck(e.target.checked)}
                  className="rounded border-slate-600 text-sky-500 focus:ring-sky-500"
                />
                Verify compilation in Docker sandbox
              </label>
            </div>
            <button
              onClick={generateTests}
              disabled={generating || !analysis}
              className="w-full py-2.5 rounded-lg bg-sky-500 hover:bg-sky-400 disabled:opacity-50 text-slate-950 text-sm font-semibold transition-colors"
            >
              {generating ? (
                <span className="flex items-center justify-center gap-2">
                  <Loader2 className="w-4 h-4 animate-spin" />
                  Generating...
                </span>
              ) : (
                'Generate Tests'
              )}
            </button>
          </div>

          {analysis && (
            <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60 space-y-3">
              <h3 className="font-semibold text-white">Analysis Summary</h3>
              <div className="grid grid-cols-2 gap-3 text-sm">
                <div className="p-3 rounded-lg bg-slate-950/50">
                  <div className="text-slate-400">Classes</div>
                  <div className="text-2xl font-bold text-white">{(analysis.totalClasses ?? 0) + (analysis.totalInterfaces ?? 0)}</div>
                </div>
                <div className="p-3 rounded-lg bg-slate-950/50">
                  <div className="text-slate-400">Methods</div>
                  <div className="text-2xl font-bold text-white">{analysis.totalMethods}</div>
                </div>
                <div className="p-3 rounded-lg bg-slate-950/50">
                  <div className="text-slate-400">Max Complexity</div>
                  <div className="text-2xl font-bold text-white">{analysis.maxComplexity}</div>
                </div>
                <div className="p-3 rounded-lg bg-slate-950/50">
                  <div className="text-slate-400">High Risk</div>
                  <div className="text-2xl font-bold text-rose-400">{analysis.highRiskMethodCount}</div>
                </div>
              </div>
            </div>
          )}
        </div>

        <div className="lg:col-span-2 space-y-4">
          <div className="rounded-xl border border-slate-800 bg-slate-900/60 overflow-hidden">
            <div className="px-5 py-3 border-b border-slate-800 flex items-center justify-between">
              <h2 className="font-semibold text-white">Generated Test Suites</h2>
              {suites.length > 0 && (
                <span className="px-2 py-1 text-xs bg-sky-500/10 text-sky-400 rounded">{suites.length} suites</span>
              )}
            </div>
            {suites.length === 0 ? (
              <div className="p-8 text-center text-sm text-slate-400">
                No test suites generated yet. Configure settings and click "Generate Tests".
              </div>
            ) : (
              <div className="divide-y divide-slate-800">
                {suites.map((suite) => {
                  const expanded = expandedSuites[suite.id]
                  return (
                    <div key={suite.id} className="overflow-hidden">
                      <button
                        onClick={() => toggleSuite(suite.id)}
                        className="w-full px-5 py-4 flex items-center justify-between hover:bg-slate-800/40 text-left"
                      >
                        <div className="flex items-center gap-3">
                          <Code className="w-5 h-5 text-sky-400" />
                          <div>
                            <div className="font-medium text-white">{suite.testClassName}</div>
                            <div className="text-xs text-slate-400">{suite.targetClassFqcn}</div>
                          </div>
                        </div>
                        <div className="flex items-center gap-3">
                          <span className={`px-2 py-1 rounded text-xs font-medium ${MODE_COLORS[suite.generationMode] || MODE_COLORS.RULE_BASED}`}>
                            {MODE_LABELS[suite.generationMode] || suite.generationMode}
                          </span>
                          <span className={`px-2 py-1 rounded text-xs font-medium ${suite.compiled ? 'bg-emerald-500/20 text-emerald-400' : 'bg-rose-500/20 text-rose-400'}`}>
                            {suite.compiled ? 'Compiled' : 'Compilation Failed'}
                          </span>
                          {expanded ? <ChevronUp className="w-4 h-4 text-slate-400" /> : <ChevronDown className="w-4 h-4 text-slate-400" />}
                        </div>
                      </button>
                      {expanded && (
                        <div className="px-5 pb-4 border-t border-slate-800 bg-slate-950/30 space-y-3">
                          {suite.compileError && (
                            <div className="p-3 rounded-lg bg-rose-500/10 border border-rose-500/20 text-rose-300 text-xs font-mono">
                              {suite.compileError}
                            </div>
                          )}
                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                            {(suite.testCases || []).map((tc) => (
                              <div key={tc.id} className="px-3 py-2 rounded-lg bg-slate-900 border border-slate-800 text-xs">
                                <div className="flex items-center justify-between">
                                  <span className="font-mono text-slate-200">{tc.testName}</span>
                                  <span className={`px-1.5 py-0.5 rounded text-[10px] font-medium ${tc.expectationType === 'EXPLICIT' ? 'bg-purple-500/20 text-purple-400' : 'bg-slate-500/20 text-slate-400'}`}>
                                    {tc.expectationType}
                                  </span>
                                </div>
                                <div className="text-slate-500 truncate mt-1">{tc.category}</div>
                              </div>
                            ))}
                            {(suite.testCases || []).length === 0 && (
                              <div className="text-slate-500 text-xs py-2">No test cases recorded for this suite.</div>
                            )}
                          </div>
                          <div className="flex items-center gap-2 pt-2 border-t border-slate-800">
                            <button
                              onClick={() => goToExecution(suite.id)}
                              disabled={!suite.compiled}
                              className="flex-1 py-2 rounded-lg bg-sky-500 hover:bg-sky-400 disabled:opacity-50 disabled:cursor-not-allowed text-slate-950 text-sm font-medium transition-colors flex items-center justify-center gap-2"
                            >
                              <Play className="w-4 h-4" />
                              Execute
                            </button>
                            <button
                              onClick={() => regenerateSuite(suite.id)}
                              disabled={generating}
                              className="px-3 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-sm transition-colors"
                              title="Regenerate"
                            >
                              <RefreshCw className="w-4 h-4" />
                            </button>
                            <button
                              onClick={() => deleteSuite(suite.id)}
                              className="px-3 py-2 rounded-lg bg-rose-500/20 hover:bg-rose-500/30 border border-rose-500/30 text-rose-300 text-sm transition-colors"
                              title="Delete"
                            >
                              <Trash2 className="w-4 h-4" />
                            </button>
                          </div>
                        </div>
                      )}
                    </div>
                  )
                })}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}
