import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { acceptInvitation, getInvitation } from '../api'
import { useAuth } from '../auth/AuthContext'
import type { InviteInfo } from '../types'

export default function SetPassword() {
  const navigate = useNavigate()
  const { signedOut } = useAuth()
  // The token is read from the # part of the URL; it is never sent to the server in the URL
  const [token] = useState(() => new URLSearchParams(window.location.hash.slice(1)).get('token') ?? '')

  const [info, setInfo] = useState<InviteInfo | null>(null)
  const [loadError, setLoadError] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  // Remove the token from the address bar and the browser history
  useEffect(() => {
    if (window.location.hash) window.history.replaceState(null, '', window.location.pathname)
  }, [])

  useEffect(() => {
    if (!token) { setLoadError('The link does not contain a token.'); return }
    getInvitation(token).then(setInfo).catch((e) => setLoadError((e as Error).message))
  }, [token])

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    if (password.length < 8) { setError('The password must be at least 8 characters.'); return }
    if (password !== confirm) { setError('The passwords do not match.'); return }
    setSaving(true)
    try {
      await acceptInvitation(token, password)
      // The server also ended any session that was open in this browser (e.g. the manager's).
      // The student signs in with their own account on the login page.
      signedOut()
      navigate('/login', { replace: true, state: { activated: true, email: info?.email } })
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="center-page">
      <div className="card auth-card">
        <h1>Welcome</h1>

        {loadError && <p className="error">{loadError}</p>}

        {info && (
          <form onSubmit={handleSubmit} className="form">
            <p>Hello <b>{info.fullName}</b>, set a password for your account <b>{info.email}</b>.</p>
            <label>New password
              <input type="password" autoComplete="new-password" value={password}
                onChange={(e) => setPassword(e.target.value)} required />
            </label>
            <label>Confirm password
              <input type="password" autoComplete="new-password" value={confirm}
                onChange={(e) => setConfirm(e.target.value)} required />
            </label>
            {error && <p className="error">{error}</p>}
            <button type="submit" disabled={saving}>{saving ? 'Saving...' : 'Set password'}</button>
          </form>
        )}
      </div>
    </div>
  )
}
