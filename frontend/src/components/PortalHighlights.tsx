import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getMyAnnouncements, getMyBedding } from '../api'
import { formatDate, formatDateTime } from '../labels'
import type { StudentAnnouncement, StudentBeddingItem } from '../types'

export default function PortalHighlights() {
  const [announcements, setAnnouncements] = useState<StudentAnnouncement[]>([])
  const [bedding, setBedding] = useState<StudentBeddingItem[]>([])

  useEffect(() => {
    Promise.all([getMyAnnouncements(), getMyBedding()])
      .then(([a, b]) => { setAnnouncements(a); setBedding(b) })
      .catch(() => { /*highlights are optional, the rest of the page still works */ })
  }, [])

  const next = bedding[0]

  return (
    <>
      {next && (
        <div className="info-card">
          <b>Next bedding change: {formatDate(next.date)}</b>
          {next.note && <div>{next.note}</div>}
        </div>
      )}

      {announcements.length > 0 && (
        <>
          <h2>Announcements</h2>
          <div className="stack">
            {announcements.slice(0, 3).map((a) => (
              <div className="info-card" key={a.id}>
                <h3>{a.title}</h3>
                <div className="pre">{a.body}</div>
                <div className="meta">Posted {formatDateTime(a.createdAt)}</div>
              </div>
            ))}
          </div>
          {announcements.length > 3 && (
            <p><Link className="link" to="/portal/announcements">See all announcements</Link></p>
          )}
        </>
      )}
    </>
  )
}