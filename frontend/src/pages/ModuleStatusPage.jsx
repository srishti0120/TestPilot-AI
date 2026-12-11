import { Link } from 'react-router-dom'
import { Wrench } from 'lucide-react'

export default function ModuleStatusPage({ title, phase, description }) {
  return (
    <div className="max-w-2xl p-8 rounded-2xl border border-slate-800 bg-slate-900/60 space-y-4">
      <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-amber-500/10 border border-amber-500/20 text-amber-300 text-xs font-medium">
        <Wrench className="w-3.5 h-3.5" />
        Scheduled for {phase}
      </div>
      <h1 className="text-2xl font-bold text-white">{title}</h1>
      <p className="text-sm text-slate-400">{description}</p>
      <Link
        to="/projects"
        className="inline-block px-4 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-sm text-white transition-colors"
      >
        Back to Projects
      </Link>
    </div>
  )
}
