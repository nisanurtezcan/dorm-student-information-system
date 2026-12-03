import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { homeFor, useAuth } from '../auth/AuthContext'

const ROLE_LABEL = { MANAGER: 'manager', STUDENT: 'student' } as const

interface LoginState { activated?: boolean; email?: string }

export default function Login() {
  const { user, loading, login, logout } = useAuth()
  const navigate = useNavigate()
  const state = (useLocation().state ?? {}) as LoginState
  const [email, setEmail] = useState(state.email ?? '')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setBusy(true)
    try {
      // The new sign-in replaces any session that was open in this browser
      const u = await login(email, password)
      navigate(homeFor(u.role), { replace: true })
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  if (loading) return <p style={{ padding: 24 }}>Loading...</p>

  // Someone is already signed in in this browser: do not jump into their pages silently.
  // The person at the screen chooses to continue or to sign out and use another account.
  if (user) {
    return (
      <div className="center-page">
        <div className="card auth-card">
          <h1>Dorm Management</h1>
          <p>You are signed in as <b>{user.displayName}</b> ({ROLE_LABEL[user.role]}).</p>
          <div className="toolbar">
            <Link to={homeFor(user.role)}><button>Continue</button></Link>
            <button className="secondary" onClick={() => logout()}>Sign out and use another account</button>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="center-page">
      <div className="card auth-card">
        <h1>Dorm Management</h1>
        {state.activated && <p>Your account is active. Sign in with your email and new password.</p>}
        <form onSubmit={handleSubmit} className="form">
          <label>Email
            <input type="email" autoComplete="username" value={email}
              onChange={(e) => setEmail(e.target.value)} required />
          </label>
          <label>Password
            <input type="password" autoComplete="current-password" value={password}
              onChange={(e) => setPassword(e.target.value)} required />
          </label>
          {error && <p className="error">{error}</p>}
          <button type="submit" disabled={busy}>{busy ? 'Signing in...' : 'Sign in'}</button>
          <p className="muted small">
            Students who have not set a password yet should use the invitation link sent by email.
          </p>
        </form>
      </div>
    </div>
  )
}
