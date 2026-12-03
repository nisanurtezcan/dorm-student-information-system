import { useCallback, useEffect, useMemo, useState } from 'react'
import { cancelHousingRequest, getHousingRequests } from '../api'
import AssignModal from '../components/AssignModal'
import RequestModal from '../components/RequestModal'
import type { HousingRequestItem } from '../types'
import { levelLabel } from '../labels'

export default function HousingRequests() {
  const [status, setStatus] = useState('PENDING')
  const [items, setItems] = useState<HousingRequestItem[]>([])
  const [search, setSearch] = useState('')
  const [gender, setGender] = useState('')
  const [selected, setSelected] = useState<Set<number>>(new Set())
  const [formOpen, setFormOpen] = useState(false)
  const [editing, setEditing] = useState<HousingRequestItem | null>(null)
  const [assignOpen, setAssignOpen] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const load = useCallback(async () => {
    try {
      setItems(await getHousingRequests(status))
      setSelected(new Set())
    } catch (err) {
      setError((err as Error).message)
    }
  }, [status])

  useEffect(() => { load() }, [load])

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase()
    return items.filter((r) =>
      (!gender || r.gender === gender) &&
      (!q || [r.studentName, r.roomTypeName ?? '', r.note ?? '', ...r.roommateNames].some((v) => v.toLowerCase().includes(q))))
  }, [items, search, gender])

  const selectable = filtered.filter((r) => r.status === 'PENDING')
  const allSelected = selectable.length > 0 && selectable.every((r) => selected.has(r.id))

  function toggle(id: number) {
    setSelected((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id); else next.add(id)
      return next
    })
  }

  async function cancel(r: HousingRequestItem) {
    if (!confirm(`Cancel the request of ${r.studentName}?`)) return
    setError('')
    try { await cancelHousingRequest(r.id); await load() } catch (err) { setError((err as Error).message) }
  }

  return (
    <div>
      <h1>Housing Requests</h1>
      <p className="muted">
        Students can send a request from the portal (dates, room type and a note). Enter other requests yourself, then select the pending ones and run the automatic assignment.
        If a student's note asks for a roommate, open the request with Edit and add the roommate.
        To place female and male students in separate buildings, filter by gender and run the assignment separately.
      </p>

      <div className="toolbar">
        <input className="search" placeholder="Search student, roommate, type, note..." value={search}
          onChange={(e) => setSearch(e.target.value)} />
        <select value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="PENDING">Pending</option>
          <option value="ASSIGNED">Assigned</option>
          <option value="CANCELLED">Cancelled</option>
          <option value="">All</option>
        </select>
        <select value={gender} onChange={(e) => setGender(e.target.value)}>
          <option value="">All genders</option>
          <option value="FEMALE">Female</option>
          <option value="MALE">Male</option>
        </select>
        <button onClick={() => { setEditing(null); setFormOpen(true) }}>+ New request</button>
        <button disabled={selected.size === 0} onClick={() => setAssignOpen(true)}>
          Auto-assign selected ({selected.size})
        </button>
      </div>

      {notice && <p>{notice}</p>}
      {error && <p className="error">{error}</p>}

      <div className="card table-scroll">
        <table>
          <thead>
            <tr>
              <th><input type="checkbox" checked={allSelected}
                onChange={() => setSelected(allSelected ? new Set() : new Set(selectable.map((r) => r.id)))} /></th>
              <th>Student</th><th>Created by</th><th>Gender</th><th>Dates</th><th>Type</th><th>Per room</th>
              <th>Wants to stay with</th><th>Note</th><th>Status</th><th></th>
            </tr>
          </thead>
          <tbody>
            {filtered.map((r) => (
              <tr key={r.id}>
                <td><input type="checkbox" disabled={r.status !== 'PENDING'} checked={selected.has(r.id)} onChange={() => toggle(r.id)} /></td>
                <td>{r.studentName}</td>
                <td>{r.createdByStudent ? 'Student' : 'Manager'}</td>
                <td>{r.gender ?? '-'}</td>
                <td>{r.startDate} to {r.endDate}</td>
                <td>{r.roomTypeName ?? <span className="muted">any</span>}</td>
                <td>{levelLabel(r.occupancyLevel)}</td>
                <td className="wrap">{r.roommateNames.length ? r.roommateNames.join(', ') : '-'}</td>
                <td className="wrap">{r.note ?? '-'}</td>
                <td><span className={`badge rq-${r.status.toLowerCase()}`}>{r.status}</span></td>
                <td className="actions">
                  {r.status === 'PENDING' && (
                    <>
                      <button className="small" onClick={() => { setEditing(r); setFormOpen(true) }}>Edit</button>
                      <button className="small secondary" onClick={() => cancel(r)}>Cancel</button>
                    </>
                  )}
                </td>
              </tr>
            ))}
            {filtered.length === 0 && <tr><td colSpan={11} className="muted">No records.</td></tr>}
          </tbody>
        </table>
      </div>

      {formOpen && (
        <RequestModal item={editing} onClose={() => setFormOpen(false)}
          onSaved={() => { setFormOpen(false); load() }} />
      )}
      {assignOpen && (
        <AssignModal requestIds={[...selected]} onClose={() => setAssignOpen(false)}
          onDone={(n) => { setAssignOpen(false); setNotice(`${n} draft contract(s) created. You can sign them on the Contracts page.`); load() }} />
      )}
    </div>
  )
}