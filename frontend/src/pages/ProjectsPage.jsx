import { useEffect, useState } from 'react'
import { UploadCloud, Trash2, FileCode2, FolderGit2, Plus, Search, Play } from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import apiClient from '../api/client'

export default function ProjectsPage() {
  const [projects, setProjects] = useState([])
  const [selectedProject, setSelectedProject] = useState(null)
  const [versionFiles, setVersionFiles] = useState([])
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [file, setFile] = useState(null)
  const [uploading, setUploading] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  const loadProjects = async () => {
    const res = await apiClient.get('/projects')
    setProjects(res.data.data || [])
  }

  useEffect(() => {
    loadProjects().catch((err) => setError(err.response?.data?.message || 'Failed to load projects'))
  }, [])

  const selectProject = async (projectId) => {
    setError('')
    const res = await apiClient.get(`/projects/${projectId}`)
    const detail = res.data.data
    setSelectedProject(detail)
    if (detail.versions?.length > 0) {
      const filesRes = await apiClient.get(`/projects/versions/${detail.versions[0].id}/files`)
      setVersionFiles(filesRes.data.data || [])
    } else {
      setVersionFiles([])
    }
  }

  const handleUpload = async (e) => {
    e.preventDefault()
    if (!file) {
      setError('Please select a .zip archive containing a Maven project.')
      return
    }
    setError('')
    setSuccess('')
    setUploading(true)
    try {
      const formData = new FormData()
      formData.append('name', name)
      formData.append('description', description)
      formData.append('file', file)
      const res = await apiClient.post('/projects', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      setName('')
      setDescription('')
      setFile(null)
      setSuccess('Project uploaded and validated securely.')
      await loadProjects()
      await selectProject(res.data.data.project.id)
    } catch (err) {
      setError(err.response?.data?.message || 'Upload failed.')
    } finally {
      setUploading(false)
    }
  }

  const handleUploadVersion = async (projectId, versionFile) => {
    if (!versionFile) return
    setError('')
    setSuccess('')
    const formData = new FormData()
    formData.append('file', versionFile)
    try {
      await apiClient.post(`/projects/${projectId}/versions`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      setSuccess('New project version uploaded.')
      await loadProjects()
      await selectProject(projectId)
    } catch (err) {
      setError(err.response?.data?.message || 'Version upload failed.')
    }
  }

  const handleDelete = async (projectId) => {
    setError('')
    try {
      await apiClient.delete(`/projects/${projectId}`)
      if (selectedProject?.project?.id === projectId) {
        setSelectedProject(null)
        setVersionFiles([])
      }
      await loadProjects()
    } catch (err) {
      setError(err.response?.data?.message || 'Delete failed.')
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-white">Project Management</h1>
        <p className="text-sm text-slate-400">
          Upload Maven `.zip` archives with ZIP-Slip validation and manage versioned source trees.
        </p>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-sm">
          {error}
        </div>
      )}
      {success && (
        <div className="p-4 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-emerald-300 text-sm">
          {success}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <form onSubmit={handleUpload} className="p-5 rounded-xl border border-slate-800 bg-slate-900/60 space-y-4">
          <div className="flex items-center gap-2 font-semibold text-white">
            <UploadCloud className="w-5 h-5 text-sky-400" />
            Upload New Project
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">Project Name</label>
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Banking System"
              className="w-full px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">Description</label>
            <textarea
              rows={2}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Optional summary"
              className="w-full px-3 py-2 rounded-lg bg-slate-950 border border-slate-700 text-sm text-white"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">Maven Project Archive (.zip)</label>
            <input
              type="file"
              accept=".zip"
              required
              onChange={(e) => setFile(e.target.files?.[0] || null)}
              className="w-full text-xs text-slate-300 file:mr-3 file:py-1.5 file:px-3 file:rounded-md file:border-0 file:bg-slate-800 file:text-slate-200 hover:file:bg-slate-700"
            />
          </div>
          <button
            type="submit"
            disabled={uploading}
            className="w-full py-2.5 rounded-lg bg-sky-500 hover:bg-sky-400 disabled:opacity-50 text-slate-950 text-sm font-semibold transition-colors"
          >
            {uploading ? 'Uploading & Validating...' : 'Upload Project'}
          </button>
        </form>

        <div className="lg:col-span-2 space-y-4">
          <div className="rounded-xl border border-slate-800 bg-slate-900/60 overflow-hidden">
            <div className="px-5 py-3.5 border-b border-slate-800 font-semibold text-white">
              Your Projects ({projects.length})
            </div>
            {projects.length === 0 ? (
              <div className="p-6 text-sm text-slate-400">No projects uploaded yet.</div>
            ) : (
              <div className="divide-y divide-slate-800">
                {projects.map((p) => (
                  <div
                    key={p.id}
                    className="px-5 py-4 flex flex-wrap items-center justify-between gap-3 hover:bg-slate-800/40"
                  >
                    <button
                      type="button"
                      onClick={() => selectProject(p.id)}
                      className="text-left flex-1"
                    >
                      <div className="font-medium text-white flex items-center gap-2">
                        <FolderGit2 className="w-4 h-4 text-sky-400" />
                        {p.name}
                      </div>
                      <div className="text-xs text-slate-400 mt-0.5">
                        Latest: v{p.latestVersionNumber} • Versions: {p.versionCount} • Status: {p.latestAnalysisStatus}
                      </div>
                    </button>
                    <div className="flex items-center gap-2">
                      <label className="cursor-pointer inline-flex items-center gap-1 px-2.5 py-1.5 rounded-md bg-slate-800 hover:bg-slate-700 text-xs text-slate-200">
                        <Plus className="w-3.5 h-3.5" />
                        New Version
                        <input
                          type="file"
                          accept=".zip"
                          className="hidden"
                          onChange={(e) => handleUploadVersion(p.id, e.target.files?.[0])}
                        />
                      </label>
                      <button
                        type="button"
                        onClick={() => handleDelete(p.id)}
                        className="p-1.5 rounded-md text-slate-400 hover:text-rose-400 hover:bg-rose-500/10"
                        title="Delete project"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          {selectedProject && (
            <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-5 space-y-4">
              <div className="flex items-center justify-between">
                <h2 className="font-semibold text-white">
                  {selectedProject.project.name} — Version History
                </h2>
                <span className="text-xs text-slate-400">
                  {versionFiles.length} Java source files indexed
                </span>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                {selectedProject.versions.map((v) => (
                  <div key={v.id} className="p-3 rounded-lg border border-slate-800 bg-slate-950/60 text-xs space-y-1">
                    <div className="flex justify-between font-medium text-white">
                      <span>Version v{v.versionNumber}</span>
                      <span className="text-sky-400">{v.analysisStatus}</span>
                    </div>
                    <div className="text-slate-400 truncate">Archive: {v.originalFilename}</div>
                    <div className="text-slate-400">
                      Files: {v.fileCount} total / {v.javaFileCount} Java
                    </div>
                    <div className="flex items-center gap-2 pt-2 border-t border-slate-800">
                      <Link
                        to={`/analysis/${v.id}`}
                        className="flex-1 px-2 py-1.5 rounded-md bg-slate-800 hover:bg-slate-700 text-xs text-slate-200 text-center transition-colors flex items-center justify-center gap-1"
                      >
                        <Search className="w-3.5 h-3.5" />
                        Analyze
                      </Link>
                      <Link
                        to={`/generate/${v.id}`}
                        className="flex-1 px-2 py-1.5 rounded-md bg-sky-500/20 hover:bg-sky-500/30 border border-sky-500/30 text-xs text-sky-300 text-center transition-colors flex items-center justify-center gap-1"
                      >
                        <Play className="w-3.5 h-3.5" />
                        Generate
                      </Link>
                    </div>
                    <div className="flex flex-wrap items-center gap-1.5 pt-2">
                      {[
                        { to: '/executions', label: 'Execution' },
                        { to: '/results', label: 'Results' },
                        { to: '/coverage', label: 'Coverage' },
                        { to: '/mutation', label: 'Mutation' },
                        { to: '/regression', label: 'Regression' },
                        { to: '/reports', label: 'Reports' },
                      ].map((mod) => (
                        <Link
                          key={mod.to}
                          to={`${mod.to}?versionId=${v.id}`}
                          className="px-2 py-1 rounded-md bg-slate-800 hover:bg-slate-700 text-[11px] text-slate-300 transition-colors"
                        >
                          {mod.label}
                        </Link>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
              <div className="space-y-1.5 max-h-56 overflow-y-auto">
                {versionFiles.map((f) => (
                  <div
                    key={f.id}
                    className="flex items-center justify-between px-3 py-2 rounded-md bg-slate-950/50 text-xs"
                  >
                    <span className="flex items-center gap-2 text-slate-200 truncate">
                      <FileCode2 className="w-3.5 h-3.5 text-sky-400 shrink-0" />
                      {f.relativePath}
                    </span>
                    <span className="text-slate-400 shrink-0">{f.lineCount} LOC</span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
