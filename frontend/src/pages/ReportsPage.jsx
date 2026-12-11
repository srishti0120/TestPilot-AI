import { useEffect, useState } from 'react'
import { FileText, Download, ChevronDown, ChevronUp, Loader2, AlertCircle, CheckCircle, XCircle, Search } from 'lucide-react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import apiClient from '../api/client'
import { useProjectVersion, VersionSelector } from '../context/ProjectVersionContext'

const STATUS_COLORS = {
  PASSED: 'bg-emerald-500/20 text-emerald-400',
  FAILED: 'bg-rose-500/20 text-rose-400',
  ERROR: 'bg-red-500/20 text-red-400',
  SKIPPED: 'bg-amber-500/20 text-amber-400',
}

export default function ReportsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const { selectedVersionId, setSelectedVersionId } = useProjectVersion()

  const [executions, setExecutions] = useState([])
  const [reports, setReports] = useState([])
  const [selectedReport, setSelectedReport] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [generating, setGenerating] = useState(false)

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

  const fetchReports = async (execId) => {
    setLoading(true)
    setError('')
    try {
      const res = await apiClient.get('/executions/' + execId + '/reports')
      setReports(res.data.data || [])
    } catch (err) {
      if (err.response?.status === 404) {
        setError('No reports available for this execution.')
      } else {
        setError(err.response?.data?.message || 'Failed to load reports')
      }
    } finally {
      setLoading(false)
    }
  }

  const generateReport = async (execId, format) => {
    setGenerating(true)
    setError('')
    try {
      const res = await apiClient.post('/executions/' + execId + '/reports', { format })
      await fetchReports(execId)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to generate report')
    } finally {
      setGenerating(false)
    }
  }

  const downloadReport = async (report) => {
    try {
      const res = await apiClient.get('/reports/' + report.id + '/download', { responseType: 'blob' })
      const url = window.URL.createObjectURL(new Blob([res.data]))
      const link = document.createElement('a')
      link.href = url
      link.setAttribute('download', report.fileName)
      document.body.appendChild(link)
      link.click()
      link.remove()
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to download report')
    }
  }

  const viewReport = (report) => {
    setSelectedReport(report)
  }

  const closeReportViewer = () => {
    setSelectedReport(null)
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
      fetchReports(executionId)
    }
  }, [executionId])

  const handleVersionChange = (vId) => {
    setSelectedVersionIdLocal(vId)
    setSelectedVersionId(vId)
  }

  const handleExecutionChange = (execId) => {
    setSearchParams({ versionId: selectedVersionIdLocal, executionId: execId })
  }

  // No version selected - show inline selector
  if (!selectedVersionIdLocal) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-white">Reports & Analytics</h1>
          <p className="text-sm text-slate-400">Generate and download comprehensive test reports</p>
        </div>
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="mb-6">
            <h3 className="text-lg font-medium text-white mb-2">Select Project Version</h3>
            <p className="text-sm text-slate-400 mb-4">Choose a project version to generate reports.</p>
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
          <h1 className="text-2xl font-bold text-white">Reports & Analytics</h1>
          <p className="text-sm text-slate-400">Generate and download comprehensive test reports</p>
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
            Loading reports...
          </div>
        </div>
      )}

      {!loading && reports.length === 0 && executionId && (
        <div className="p-8 rounded-xl border border-slate-800 bg-slate-900/60 text-center">
          <h3 className="text-lg font-medium text-white mb-2">No Reports Generated</h3>
          <p className="text-sm text-slate-400 mb-6">Generate a new report for this execution.</p>
          <div className="flex gap-3 justify-center">
            <button
              onClick={() => generateReport(executionId, 'HTML')}
              disabled={generating}
              className="px-6 py-3 rounded-lg bg-sky-500 hover:bg-sky-400 disabled:opacity-50 text-slate-950 font-semibold transition-colors"
            >
              <FileText className="w-4 h-4 inline mr-2" />
              Generate HTML Report
            </button>
            <button
              onClick={() => generateReport(executionId, 'PDF')}
              disabled={generating}
              className="px-6 py-3 rounded-lg bg-emerald-500 hover:bg-emerald-400 disabled:opacity-50 text-white font-semibold transition-colors"
            >
              <FileText className="w-4 h-4 inline mr-2" />
              Generate PDF Report
            </button>
          </div>
        </div>
      )}

      {!loading && reports.length > 0 && (
        <div className="space-y-4">
          <h3 className="font-semibold text-white">Available Reports</h3>
          <div className="space-y-3">
            {reports.map((report) => (
              <div key={report.id} className="p-4 rounded-xl border border-slate-800 bg-slate-900/60 flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="p-2 rounded-lg bg-slate-800">
                    <FileText className="w-5 h-5 text-sky-400" />
                  </div>
                  <div>
                    <div className="font-medium text-white">{report.fileName}</div>
                    <div className="text-xs text-slate-400">
                      {report.format} &bull; {new Date(report.createdAt).toLocaleString()} &bull; {report.sizeBytes} bytes
                    </div>
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    onClick={() => viewReport(report)}
                    className="px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-sm text-slate-200 transition-colors"
                  >
                    View
                  </button>
                  <button
                    onClick={() => downloadReport(report)}
                    className="px-3 py-1.5 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-sm font-medium transition-colors flex items-center gap-1.5"
                  >
                    <Download className="w-4 h-4" />
                    Download
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}
