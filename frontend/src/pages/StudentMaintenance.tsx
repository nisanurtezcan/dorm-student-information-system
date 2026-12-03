import { useCallback, useEffect, useState } from 'react'
import { createMaintenance, getMyMaintenance } from '../api'
import Pager from '../components/Pager'
import PortalHeader from '../components/PortalHeader'
import { formatDateTime, locationText } from '../labels'
import type { MaintenanceItem, PageResult } from '../types'

export default function StudentMaintenance() {
  const [page, setPage] = useState(0)
  const [data, setData] = useState<PageResult<MaintenanceItem> | null>(null)
  const [location, setLocation] = useState('')
  const [description, setDescription] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const load = useCallback(async () => {
    try {
      setData(await getMyMaintenance(page))
    } catch (err) {
      setError((err as Error).message)
    }
  }, [page])

  useEffect(() => { load() }, [load])

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setNotice('')
    setSaving(true)
    try {
      await createMaintenance({ location, description })
      setLocation('')
      setDescription('')
      setNotice('Your report has been sent.')
      setPage(0)
      load()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="portal">
      <PortalHeader />
      <main className="portal-content">
        <h1>Maintenance</h1>
        <p className="muted">
          Report a problem in your room or in the dorm. Your room is added automatically; write the place if the
          problem is somewhere else.
        </p>

        <div className="card">
          <form onSubmit={handleSubmit} className="form">
            <label>Where? (optional if it is in your room, e.g. "kitchen, 3rd floor")
              <input value={location} maxLength={100} onChange={(e) => setLocation(e.target.value)} />
            </label>
            <label>What is the problem?
              <textarea rows={4} maxLength={1000} value={description}
                onChange={(e) => setDescription(e.target.value)} required />
            </label>
            <div>
              <button type="submit" disabled={saving}>{saving ? 'Sending...' : 'Send report'}</button>
            </div>
          </form>
        </div>
        {notice && <p>{notice}</p>}
        {error && <p className="error">{error}</p>}

        <h2>My reports</h2>
        <div className="card table-scroll">
          <table>
            <thead>
              <tr><th>Reported</th><th>Location</th><th>Description</th><th>Status</th><th>Manager note</th></tr>
            </thead>
            <tbody>
              {data?.items.map((m) => (
                <tr key={m.id}>
                  <td>{formatDateTime(m.createdAt)}</td>
                  <td>{locationText(m)}</td>
                  <td className="wrap">{m.description}</td>
                  <td><span className={`badge mt-${m.status.toLowerCase()}`}>{m.status}</span></td>
                  <td className="wrap">{m.managerNote ?? '-'}</td>
                </tr>
              ))}
              {data && data.items.length === 0 && <tr><td colSpan={5} className="muted">No records.</td></tr>}
            </tbody>
          </table>
        </div>
        {data && <Pager page={data.page} size={data.size} total={data.total} onChange={setPage} />}
      </main>
    </div>
  )
}
