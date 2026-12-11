import { Outlet, useLocation, useNavigate } from 'react-router-dom'
import {
  LayoutDashboard,
  FolderKanban,
  Code2,
  Sparkles,
  Terminal,
  CheckCircle2,
  ShieldCheck,
  Bug,
  GitCompare,
  FileText,
  LogOut,
  Cpu,
  ArrowRight,
} from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { useProjectVersion } from '../context/ProjectVersionContext'
import { ErrorBoundary } from '../components/ErrorBoundary'

const navItems = [
  { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { to: '/projects', label: 'Projects', icon: FolderKanban },
  { to: '/analysis', label: 'Code Analysis', icon: Code2, requiresVersion: true },
  { to: '/generate', label: 'Test Generation', icon: Sparkles, requiresVersion: true },
  { to: '/executions', label: 'Execution Monitor', icon: Terminal, requiresVersion: true },
  { to: '/results', label: 'Test Results', icon: CheckCircle2, requiresVersion: true },
  { to: '/coverage', label: 'Coverage Analysis', icon: ShieldCheck, requiresVersion: true },
  { to: '/mutation', label: 'Mutation Testing', icon: Bug, requiresVersion: true },
  { to: '/regression', label: 'Regression Testing', icon: GitCompare, requiresVersion: true },
  { to: '/reports', label: 'Reports & Analytics', icon: FileText, requiresVersion: true },
]

export default function DashboardLayout() {
  const { user, logout } = useAuth()
  const { selectedVersionId } = useProjectVersion()
  const navigate = useNavigate()
  const location = useLocation()

  const isActive = (to) => location.pathname === to || location.pathname.startsWith(to + '/')

  const handleLogout = () => {
    logout()
    navigate('/login')
  }

  const handleNavClick = (item) => {
    // Keep the selected project version across navigation so users do not
    // have to re-pick a version after visiting a non-version page.
    if (selectedVersionId) {
      navigate(`${item.to}?versionId=${selectedVersionId}`)
    } else {
      navigate(item.to)
    }
  }

  return (
    <div className="flex min-h-screen bg-slate-950 text-slate-100">
      <aside className="w-64 shrink-0 border-r border-slate-800 bg-slate-900/70 flex flex-col">
        <div className="h-16 px-5 flex items-center gap-2.5 border-b border-slate-800">
          <div className="p-2 rounded-lg bg-sky-500/15 text-sky-400">
            <Cpu className="w-5 h-5" />
          </div>
          <div>
            <div className="font-semibold tracking-tight text-white">TestPilot AI</div>
            <div className="text-[11px] text-slate-400">Quality Intelligence</div>
          </div>
        </div>

        <nav className="flex-1 p-3 space-y-1 overflow-y-auto">
          {navItems.map(({ to, label, icon: Icon, requiresVersion }) => (
            <button
              key={to}
              onClick={() => handleNavClick({ to, requiresVersion })}
              className={`flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors w-full text-left ${
                isActive(to)
                  ? 'bg-sky-500/15 text-sky-400 border border-sky-500/30'
                  : 'text-slate-400 hover:text-slate-100 hover:bg-slate-800/60'
              }`}
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span>{label}</span>
              {requiresVersion && <ArrowRight className="w-3.5 h-3.5 text-slate-500 ml-auto" />}
            </button>
          ))}
        </nav>

        <div className="p-4 border-t border-slate-800">
          <div className="mb-3">
            <div className="text-sm font-medium text-white truncate">{user?.fullName}</div>
            <div className="text-xs text-slate-400 truncate">{user?.email}</div>
          </div>
          <button
            onClick={handleLogout}
            className="w-full flex items-center justify-center gap-2 px-3 py-2 rounded-lg text-sm font-medium bg-slate-800 hover:bg-slate-700 text-slate-200 transition-colors"
          >
            <LogOut className="w-4 h-4" />
            Sign out
          </button>
        </div>
      </aside>

      <main className="flex-1 overflow-y-auto p-6 lg:p-8">
        <ErrorBoundary key={location.pathname}>
          <Outlet />
        </ErrorBoundary>
      </main>
    </div>
  )
}
