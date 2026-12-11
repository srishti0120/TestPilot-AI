import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import apiClient from '../api/client'

const ProjectVersionContext = createContext(null)

export function ProjectVersionProvider({ children }) {
  const [versions, setVersions] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  const [searchParams, setSearchParams] = useSearchParams()

  // The URL query parameter is the single source of truth for the selected
  // version. Mirroring it into separate React state created a feedback loop
  // (state -> URL -> state) that fought navigation and rewrote the URL on
  // every render. Deriving it directly keeps the selection stable across
  // navigation and refresh.
  const selectedVersionId = searchParams.get('versionId') || null

  const fetchVersions = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const res = await apiClient.get('/projects/versions')
      const data = res.data?.data ?? res.data ?? []
      setVersions(Array.isArray(data) ? data : [])
    } catch (err) {
      setError(err.message || 'Failed to load project versions')
      setVersions([])
    } finally {
      setLoading(false)
    }
  }, [])

  // Update the URL, preserving unrelated params (executionId, suiteId, ...).
  const setSelectedVersionId = useCallback((id) => {
    const normalized = id ? String(id) : ''
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev)
      if (normalized) {
        next.set('versionId', normalized)
      } else {
        next.delete('versionId')
      }
      return next
    }, { replace: true })
  }, [setSearchParams])

  // Fetch versions on mount
  useEffect(() => {
    fetchVersions()
  }, [fetchVersions])

  const value = {
    versions,
    selectedVersionId,
    setSelectedVersionId,
    loading,
    error,
    refetch: fetchVersions,
  }

  return (
    <ProjectVersionContext.Provider value={value}>
      {children}
    </ProjectVersionContext.Provider>
  )
}

export function VersionSelector({ value, onChange }) {
  const { versions, selectedVersionId, setSelectedVersionId, loading } = useProjectVersion()

  // Support both controlled (`value` + `onChange`) and context-driven usage.
  const isControlled = typeof onChange === 'function'
  const currentValue = isControlled ? (value ?? '') : (selectedVersionId ?? '')

  const handleChange = (event) => {
    const next = event.target.value
    if (isControlled) {
      onChange(next)
    } else {
      setSelectedVersionId(next || null)
    }
  }

  return (
    <select
      value={currentValue}
      onChange={handleChange}
      disabled={loading}
      className="border border-slate-700 rounded px-3 py-2 text-sm text-white bg-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-500 disabled:opacity-60"
      aria-label="Select project version"
    >
      <option value="">{loading ? 'Loading versions...' : 'Select a project version'}</option>
      {versions.map((version) => (
        <option key={version.id} value={version.id}>
          {version.projectName} - v{version.versionNumber} ({version.analysisStatus})
        </option>
      ))}
      {!loading && versions.length === 0 && (
        <option value="" disabled>No project versions available</option>
      )}
    </select>
  )
}

export function useProjectVersion() {
  const context = useContext(ProjectVersionContext)
  if (!context) {
    throw new Error('useProjectVersion must be used within a ProjectVersionProvider')
  }
  return context
}

export default ProjectVersionContext
