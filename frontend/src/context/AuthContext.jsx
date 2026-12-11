import { createContext, useContext, useEffect, useState } from 'react'
import apiClient from '../api/client'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const raw = localStorage.getItem('testpilot_user')
    return raw ? JSON.parse(raw) : null
  })
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const token = localStorage.getItem('testpilot_token')
    if (!token) {
      setLoading(false)
      return
    }
    apiClient
      .get('/auth/me')
      .then((res) => {
        const profile = res.data.data
        setUser(profile)
        localStorage.setItem('testpilot_user', JSON.stringify(profile))
      })
      .catch(() => {
        localStorage.removeItem('testpilot_token')
        localStorage.removeItem('testpilot_user')
        setUser(null)
      })
      .finally(() => setLoading(false))
  }, [])

  const saveSession = (authPayload) => {
    localStorage.setItem('testpilot_token', authPayload.token)
    localStorage.setItem('testpilot_user', JSON.stringify(authPayload.user))
    setUser(authPayload.user)
  }

  const login = async (email, password) => {
    const res = await apiClient.post('/auth/login', { email, password })
    saveSession(res.data.data)
    return res.data.data
  }

  const register = async (fullName, email, password) => {
    const res = await apiClient.post('/auth/register', { fullName, email, password })
    saveSession(res.data.data)
    return res.data.data
  }

  const logout = () => {
    localStorage.removeItem('testpilot_token')
    localStorage.removeItem('testpilot_user')
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, loading, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  return useContext(AuthContext)
}
