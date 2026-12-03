import { useState } from 'react'
import { Link } from 'react-router-dom'
import { changePassword } from '../api'
import { homeFor, useAuth } from '../auth/AuthContext'

export default function Account() {
  const { user, setUser } = useAuth()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setMessage('')
    if (next !== confirm) { setError('The new passwords do not match.'); return }
    setBusy(true)
    try {
      setUser(await changePassword(current, next))
      setCurrent(''); setNext(''); setConfirm('')
      setMessage('Your password has been changed. Sessions on other devices were signed out.')
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="center-page">
      <div className="card auth-card">
        <p><Link className="link" to={user ? homeFor(user.role) : '/login'}>Back</Link></p>
        <h1>Account</h1>
        <p className="muted">{user?.displayName} · {user?.email}</p>
        <form onSubmit={handleSubmit} className="form">
          <label>Current password
            <input type="password" autoComplete="current-password" value={current}
              onChange={(e) => setCurrent(e.target.value)} required />
          </label>
          <label>New password (en az 8 karakter)
            <input type="password" autoComplete="new-password" value={next}
              onChange={(e) => setNext(e.target.value)} required />
          </label>
          <label>Confirm new password
            <input type="password" autoComplete="new-password" value={confirm}
              onChange={(e) => setConfirm(e.target.value)} required />
          </label>
          {error && <p className="error">{error}</p>}
          {message && <p>{message}</p>}
          <button type="submit" disabled={busy}>{busy ? 'Saving...' : 'Change password'}</button>
        </form>
      </div>
    </div>
  )
}