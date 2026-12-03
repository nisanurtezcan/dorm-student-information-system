import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getMaintenance, setMaintenanceStatus } from '../api'
import Pager from '../components/Pager'
import { formatDateTime, locationText } from '../labels'
import type { MaintenanceItem, PageResult } from '../types'

export default function Maintenance() {

  const [status, setStatus] = useState('PROCESSING')
  const [page, setPage] = useState(0)
  const [data, setData] = useState<PageResult<MaintenanceItem> | null>(null)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    try {
      setData(await getMaintenance(status, page))
      setError('')
    } catch (err) {
      setError((err as Error).message)
    }
  }, [status, page])

  useEffect(() => { load() }, [load])

  async function fix(m: MaintenanceItem) {
    const note = prompt('Note for students (optional):', m.managerNote ?? '')
    if (note === null) return
    try {
      await setMaintenanceStatus(m.id, 'FIXED', note)
      await load()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function reopen(m: MaintenanceItem) {
    if (!confirm('Set this report back to "processing"?')) return
    try {
      await setMaintenanceStatus(m.id, 'PROCESSING', m.managerNote ?? '')
      await load()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <div>
      <h1>Reported Maintenances</h1>

      <div className="toolbar">
        <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0) }}>
          <option value="PROCESSING">Processing</option>
          <option value="FIXED">Fixed</option>
          <option value="">All</option>
        </select>
      </div>

      {error && <p className="error">{error}</p>}

      <div className="card table-scroll">
        <table>
          <thead>
            <tr>
              <th>Reported</th><th>Student</th><th>Location</th>
              <th>Description</th><th>Status</th><th>Note</th><th></th>
            </tr>
          </thead>
          <tbody>
            {data?.items.map((m) => (
              <tr key={m.id}>
                <td>{formatDateTime(m.createdAt)}</td>
                <td><Link className="link" to={`/students/${m.studentId}`}>{m.studentName}</Link></td>
                <td>{locationText(m)}</td>
                <td className="wrap">{m.description}</td>
                <td><span className={`badge mt-${m.status.toLowerCase()}`}>{m.status}</span></td>
                <td className="wrap">{m.managerNote ?? '-'}</td>
                <td className="actions">
                  {m.status === 'PROCESSING' && <button className="small" onClick={() => fix(m)}>Mark fixed</button>}
                  {m.status === 'FIXED' && <button className="small secondary" onClick={() => reopen(m)}>Reopen</button>}
                </td>
              </tr>
            ))}
            {data && data.items.length === 0 && <tr><td colSpan={7} className="muted">No records.</td></tr>}
          </tbody>
        </table>
      </div>
      {data && <Pager page={data.page} size={data.size} total={data.total} onChange={setPage} />}
    </div>
  )
}