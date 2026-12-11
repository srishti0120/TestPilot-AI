import { Link } from 'react-router-dom'
import { Shield, Cpu, Container, GitCompare, ArrowRight, CheckCircle } from 'lucide-react'

export default function LandingPage() {
  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex flex-col">
      <header className="border-b border-slate-800/80 bg-slate-950/80 backdrop-blur">
        <div className="max-w-6xl mx-auto px-6 h-16 flex items-center justify-between">
          <div className="flex items-center gap-2.5 font-semibold text-lg">
            <Cpu className="w-6 h-6 text-sky-400" />
            <span>TestPilot AI</span>
          </div>
          <div className="flex items-center gap-3">
            <Link to="/login" className="px-4 py-2 text-sm text-slate-300 hover:text-white">
              Sign in
            </Link>
            <Link
              to="/register"
              className="px-4 py-2 rounded-lg text-sm font-medium bg-sky-500 hover:bg-sky-400 text-slate-950 transition-colors"
            >
              Get Started
            </Link>
          </div>
        </div>
      </header>

      <section className="flex-1 max-w-6xl mx-auto px-6 py-20 flex flex-col justify-center">
        <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-sky-500/10 border border-sky-500/20 text-sky-400 text-xs font-medium w-fit mb-6">
          Autonomous Java Testing & Quality Intelligence
        </div>
        <h1 className="text-4xl sm:text-5xl font-bold tracking-tight text-white max-w-3xl leading-tight">
          Analyze Java ASTs, Generate JUnit 5 Tests, and Execute in Isolated Docker Sandboxes.
        </h1>
        <p className="mt-5 text-lg text-slate-400 max-w-2xl">
          Upload any Maven project to inspect complexity metrics, generate rule-based and AI-assisted unit tests,
          measure JaCoCo coverage & PIT mutation scores, and compare regressions across versions.
        </p>

        <div className="mt-8 flex flex-wrap gap-4">
          <Link
            to="/register"
            className="inline-flex items-center gap-2 px-5 py-3 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold transition-colors"
          >
            Create Developer Account <ArrowRight className="w-4 h-4" />
          </Link>
          <Link
            to="/login"
            className="inline-flex items-center gap-2 px-5 py-3 rounded-lg border border-slate-700 hover:border-slate-500 text-slate-200 font-medium transition-colors"
          >
            Sign In to Workspace
          </Link>
        </div>

        <div className="mt-16 grid grid-cols-1 md:grid-cols-4 gap-4">
          {[
            { icon: Cpu, title: 'JavaParser AST Engine', desc: 'Cyclomatic complexity, branches, loops, and risk scoring.' },
            { icon: Container, title: 'Docker Sandbox', desc: 'Non-root, offline, CPU/memory-capped container execution.' },
            { icon: Shield, title: 'JaCoCo & PITest', desc: 'Real measured instruction, branch, and mutation scores.' },
            { icon: GitCompare, title: 'Version Regression', desc: 'Method-level AST diffs and execution comparisons.' },
          ].map(({ icon: Icon, title, desc }) => (
            <div key={title} className="p-5 rounded-xl border border-slate-800 bg-slate-900/50">
              <Icon className="w-5 h-5 text-sky-400 mb-3" />
              <h3 className="font-semibold text-white">{title}</h3>
              <p className="mt-1.5 text-sm text-slate-400">{desc}</p>
            </div>
          ))}
        </div>

        <div className="mt-10 flex flex-wrap items-center gap-6 text-xs text-slate-400">
          <span className="flex items-center gap-1.5"><CheckCircle className="w-3.5 h-3.5 text-emerald-400" /> ZIP-Slip Protected</span>
          <span className="flex items-center gap-1.5"><CheckCircle className="w-3.5 h-3.5 text-emerald-400" /> Zero Fabricated Metrics</span>
          <span className="flex items-center gap-1.5"><CheckCircle className="w-3.5 h-3.5 text-emerald-400" /> Java 21 + Spring Boot 3</span>
        </div>
      </section>
    </div>
  )
}
