import { useEffect, useState } from 'react'
import { getMyAnnouncements } from '../api'
import PortalHeader from '../components/PortalHeader'
import { formatDateTime } from '../labels'
import type { StudentAnnouncement } from '../types'

export default function StudentAnnouncements() {
  const [items, setItems] = useState<StudentAnnouncement[] | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    getMyAnnouncements().then(setItems).catch((e) => setError((e as Error).message))
  }, [])

  return (
    <div className="portal">
      <PortalHeader />
      <main className="portal-content">
        <h1>Announcements</h1>
        {error && <p className="error">{error}</p>}
        <div className="stack">
          {items?.map((a) => (
            <div className="info-card" key={a.id}>
              <h3>{a.title}</h3>
              <div className="pre">{a.body}</div>
              <div className="meta">
                Posted {formatDateTime(a.createdAt)}
              </div>
            </div>
          ))}
          {items && items.length === 0 && <p className="muted">There are no announcements right now.</p>}
        </div>
      </main>
    </div>
  )
}