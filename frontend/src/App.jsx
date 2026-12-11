import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AuthProvider, useAuth } from './context/AuthContext'
import DashboardLayout from './layouts/DashboardLayout'
import { ProjectVersionProvider } from './context/ProjectVersionContext'
import LandingPage from './pages/LandingPage'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'
import DashboardPage from './pages/DashboardPage'
import ProjectsPage from './pages/ProjectsPage'
import AnalysisPage from './pages/AnalysisPage'
import TestGenerationPage from './pages/TestGenerationPage'
import ExecutionMonitorPage from './pages/ExecutionMonitorPage'
import TestResultsPage from './pages/TestResultsPage'
import CoveragePage from './pages/CoveragePage'
import MutationPage from './pages/MutationPage'
import RegressionPage from './pages/RegressionPage'
import ReportsPage from './pages/ReportsPage'
import ModuleStatusPage from './pages/ModuleStatusPage'

function ProtectedRoute({ children }) {
  const { user, loading } = useAuth()
  if (loading) {
    return (
      <div className="min-h-screen bg-slate-950 flex items-center justify-center text-slate-400 text-sm">
        Loading workspace...
      </div>
    )
  }
  if (!user) {
    return <Navigate to="/login" replace />
  }
  return children
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />

          <Route
            element={
              <ProtectedRoute>
                <ProjectVersionProvider>
                  <DashboardLayout />
                </ProjectVersionProvider>
              </ProtectedRoute>
            }
          >
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/projects" element={<ProjectsPage />} />
            <Route path="/analysis" element={<AnalysisPage />} />
            <Route path="/analysis/:versionId" element={<AnalysisPage />} />
            <Route path="/generate" element={<TestGenerationPage />} />
            <Route path="/generate/:versionId" element={<TestGenerationPage />} />
            <Route path="/executions" element={<ExecutionMonitorPage />} />
            <Route path="/executions/:executionId" element={<ExecutionMonitorPage />} />
            <Route path="/results" element={<TestResultsPage />} />
            <Route path="/coverage" element={<CoveragePage />} />
            <Route path="/mutation" element={<MutationPage />} />
            <Route path="/regression" element={<RegressionPage />} />
            <Route path="/reports" element={<ReportsPage />} />
          </Route>

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  )
}