import { useEffect, useState } from 'react'
import { getMyBedding, getMyInfo } from '../api'
import PortalHeader from '../components/PortalHeader'
import { formatDate } from '../labels'
import type { InfoItem, StudentBeddingItem } from '../types'

export default function StudentInfo() {
  const [items, setItems] = useState<InfoItem[]>([])
  const [bedding, setBedding] = useState<StudentBeddingItem[]>([])
  const [error, setError] = useState('')

  useEffect(() => {
    Promise.all([getMyInfo(), getMyBedding()])
      .then(([i, b]) => { setItems(i); setBedding(b) })
      .catch((e) => setError((e as Error).message))
  }, [])

  return (
    <div className="portal">
      <PortalHeader />
      <main className="portal-content">
        <h1>Dorm info</h1>
        {error && <p className="error">{error}</p>}

        <h2>Bedding change dates</h2>
        <div className="card table-scroll">
          <table>
            <thead><tr><th>Date</th><th>Note</th></tr></thead>
            <tbody>
              {bedding.map((b) => (
                <tr key={b.date}>
                  <td><b>{formatDate(b.date)}</b></td><td className="wrap">{b.note ?? '-'}</td>
                </tr>
              ))}
              {bedding.length === 0 && <tr><td colSpan={2} className="muted">No upcoming dates.</td></tr>}
            </tbody>
          </table>
        </div>

        <h2>General information and rules</h2>
        <div className="stack">
          {items.map((i) => (
            <div className="info-card" key={i.id}>
              <h3>{i.title}</h3>
              <div className="pre">{i.body}</div>
            </div>
          ))}
          {items.length === 0 && <p className="muted">Nothing has been added yet.</p>}
        </div>
      </main>
    </div>
  )
}
