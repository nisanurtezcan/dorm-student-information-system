import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'
import { getSession, login as apiLogin, logout as apiLogout } from '../api'
import type { Role, SessionUser } from '../types'

interface AuthState {
  user: SessionUser | null
  loading: boolean
  login: (email: string, password: string) => Promise<SessionUser>
  logout: () => Promise<void>
  setUser: (u: SessionUser | null) => void
  /** Forgets the session (e.g. after the server cleared the cookie). */
  signedOut: () => void
}

const AuthContext = createContext<AuthState | null>(null)

export function homeFor(role: Role): string {
  if (role === 'STUDENT') return '/portal'
  return '/building-view'
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<SessionUser | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    getSession().then(setUser).catch(() => setUser(null)).finally(() => setLoading(false))

    // a request returned 401: the session has expired
    const onExpired = () => setUser(null)
    window.addEventListener('auth:expired', onExpired)
    return () => window.removeEventListener('auth:expired', onExpired)
  }, [])

  const login = useCallback(async (email: string, password: string) => {
    const u = await apiLogin(email, password)
    setUser(u)
    return u
  }, [])

  const logout = useCallback(async () => {
    try { await apiLogout() } finally {
      setUser(null)
    }
  }, [])

  const signedOut = useCallback(() => {
    setUser(null)
  }, [])

  return (
    <AuthContext.Provider value={{ user, loading, login, logout, setUser, signedOut }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
