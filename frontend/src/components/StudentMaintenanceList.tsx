import { useEffect, useState } from 'react'
import { getStudentMaintenance } from '../api'
import { formatDateTime, locationText } from '../labels'
import type { MaintenanceItem } from '../types'

export default function StudentMaintenanceList({ studentId }: { studentId: number }) {
  const [items, setItems] = useState<MaintenanceItem[]>([])
  const [error, setError] = useState('')

  useEffect(() => {
    getStudentMaintenance(studentId).then(setItems).catch((e) => setError((e as Error).message))
  }, [studentId])

  return (
    <div className="card table-scroll">
      {error && <p className="error">{error}</p>}
      <table>
        <thead>
          <tr><th>Reported</th><th>Location</th><th>Description</th><th>Status</th></tr>
        </thead>
        <tbody>
          {items.map((m) => (
            <tr key={m.id}>
              <td>{formatDateTime(m.createdAt)}</td>
              <td>{locationText(m)}</td>
              <td className="wrap">{m.description}</td>
              <td><span className={`badge mt-${m.status.toLowerCase()}`}>{m.status}</span></td>
            </tr>
          ))}
          {items.length === 0 && <tr><td colSpan={4} className="muted">This student has not reported any issues yet.</td></tr>}
        </tbody>
      </table>
    </div>
  )
}