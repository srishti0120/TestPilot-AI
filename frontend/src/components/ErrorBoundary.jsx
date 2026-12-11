import { Component } from 'react'

/**
 * Catches render-time errors in a subtree so a single crashing page cannot
 * blank out the whole application. It is mounted inside the dashboard layout
 * (around the routed <Outlet />), so the sidebar stays visible and usable.
 *
 * The layout gives it a `key` derived from the current route, which remounts
 * the boundary on navigation and clears any previous error.
 */
export class ErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = {
      hasError: false,
      error: null,
      errorInfo: null,
    }
  }

  static getDerivedStateFromError(error) {
    return { hasError: true, error }
  }

  componentDidCatch(error, errorInfo) {
    this.setState({ errorInfo: errorInfo?.componentStack || null })
  }

  handleReset = () => {
    this.setState({ hasError: false, error: null, errorInfo: null })
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="space-y-6">
          <div className="p-8 rounded-xl border border-rose-500/30 bg-rose-500/10">
            <h2 className="text-xl font-bold text-white mb-2">This page ran into a problem</h2>
            <p className="text-sm text-slate-400 mb-4">
              {this.state.error?.message || 'An unexpected error occurred while rendering this page.'}
            </p>
            <div className="flex items-center gap-3">
              <button
                onClick={this.handleReset}
                className="px-4 py-2 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-sm font-semibold transition-colors"
              >
                Try again
              </button>
              <button
                onClick={() => window.location.reload()}
                className="px-4 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-sm font-medium transition-colors"
              >
                Reload page
              </button>
            </div>
            {import.meta.env.DEV && this.state.errorInfo && (
              <details className="mt-4 text-xs text-slate-400 bg-slate-950 p-3 rounded overflow-x-auto">
                <summary className="cursor-pointer text-sky-400">Show component stack</summary>
                <pre className="whitespace-pre-wrap">{this.state.errorInfo}</pre>
              </details>
            )}
          </div>
        </div>
      )
    }

    return this.props.children
  }
}
