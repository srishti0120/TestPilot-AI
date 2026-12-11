import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { FolderKanban, Layers, ArrowRight, UploadCloud } from 'lucide-react'
import apiClient from '../api/client'

export default function DashboardPage() {
  const [projects, setProjects] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    apiClient
      .get('/projects')
      .then((res) => setProjects(res.data.data || []))
      .catch((err) => setError(err.response?.data?.message || 'Failed to load dashboard data.'))
      .finally(() => setLoading(false))
  }, [])

  const totalVersions = projects.reduce((sum, p) => sum + (p.versionCount || 0), 0)

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Engineering Overview</h1>
          <p className="text-sm text-slate-400">Live metrics from your uploaded Java Maven projects.</p>
        </div>
        <Link
          to="/projects"
          className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-sm font-semibold transition-colors"
        >
          <UploadCloud className="w-4 h-4" />
          Upload Maven Project
        </Link>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-sm">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="flex items-center justify-between text-slate-400 text-sm">
            <span>Total Projects</span>
            <FolderKanban className="w-4 h-4 text-sky-400" />
          </div>
          <div className="mt-2 text-3xl font-bold text-white">{loading ? '—' : projects.length}</div>
        </div>
        <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="flex items-center justify-between text-slate-400 text-sm">
            <span>Project Versions</span>
            <Layers className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="mt-2 text-3xl font-bold text-white">{loading ? '—' : totalVersions}</div>
        </div>
        <div className="p-5 rounded-xl border border-slate-800 bg-slate-900/60">
          <div className="flex items-center justify-between text-slate-400 text-sm">
            <span>Analyzed Versions</span>
            <ArrowRight className="w-4 h-4 text-amber-400" />
          </div>
          <div className="mt-2 text-3xl font-bold text-white">
            {loading ? '—' : projects.filter((p) => p.latestAnalysisStatus === 'ANALYZED').length}
          </div>
        </div>
      </div>

      <div className="rounded-xl border border-slate-800 bg-slate-900/60 overflow-hidden">
        <div className="px-5 py-4 border-b border-slate-800 flex items-center justify-between">
          <h2 className="font-semibold text-white">Recent Projects</h2>
          <Link to="/projects" className="text-xs text-sky-400 hover:underline">
            Manage all
          </Link>
        </div>

        {loading ? (
          <div className="p-6 text-sm text-slate-400">Loading projects...</div>
        ) : projects.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-400">
            No projects uploaded yet. Go to <Link to="/projects" className="text-sky-400 hover:underline">Projects</Link> to upload a Maven `.zip`.
          </div>
        ) : (
          <div className="divide-y divide-slate-800">
            {projects.map((p) => (
              <div key={p.id} className="px-5 py-4 flex items-center justify-between">
                <div>
                  <div className="font-medium text-white">{p.name}</div>
                  <div className="text-xs text-slate-400">{p.description || 'No description'}</div>
                </div>
                <div className="flex items-center gap-3 text-xs">
                  <span className="px-2.5 py-1 rounded-md bg-slate-800 text-slate-300">
                    v{p.latestVersionNumber}
                  </span>
                  <span className="px-2.5 py-1 rounded-md bg-sky-500/10 text-sky-400 border border-sky-500/20">
                    {p.latestAnalysisStatus}
                  </span>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}
