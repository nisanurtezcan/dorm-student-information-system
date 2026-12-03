import { useCallback, useEffect, useState } from 'react'
import { getHousingRoomTypes, getMyHousingRequests, sendHousingRequest } from '../api'
import PortalHeader from '../components/PortalHeader'
import { formatDateTime } from '../labels'
import type { HousingRequestItem, RoomType } from '../types'

export default function StudentHousing() {
  const [items, setItems] = useState<HousingRequestItem[]>([])
  const [types, setTypes] = useState<RoomType[]>([])
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')
  const [roomTypeId, setRoomTypeId] = useState('')
  const [note, setNote] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const load = useCallback(async () => {
    try {
      setItems(await getMyHousingRequests())
    } catch (err) {
      setError((err as Error).message)
    }
  }, [])

  useEffect(() => { load() }, [load])

  useEffect(() => {
    getHousingRoomTypes().then(setTypes).catch((e) => setError((e as Error).message))
  }, [])

  const hasPending = items.some((r) => r.status === 'PENDING')

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setNotice('')
    setSaving(true)
    try {
      await sendHousingRequest({ startDate, endDate, roomTypeId: roomTypeId ? Number(roomTypeId) : null, note })
      setStartDate('')
      setEndDate('')
      setRoomTypeId('')
      setNote('')
      setNotice('Your request has been sent. The dorm management will contact you.')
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
        <h1>Housing request</h1>
        <p className="muted">
          Enter the dates you want to stay, choose a room type and write a note if you have a wish
          (for example a person you want to stay with). The dorm management decides on the room.
        </p>

        {notice && <p>{notice}</p>}
        {error && <p className="error">{error}</p>}

        {hasPending ? (
          <p className="muted">You already have a pending request. You can send a new one after it is processed.</p>
        ) : (
          <div className="card">
            <form onSubmit={handleSubmit} className="form">
              <label>Stay from
                <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} required />
              </label>
              <label>Stay until
                <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} required />
              </label>
              <label>Room type
                <select value={roomTypeId} onChange={(e) => setRoomTypeId(e.target.value)}>
                  <option value="">Any</option>
                  {types.map((t) => <option key={t.id} value={t.id}>{t.name} ({t.capacity} beds)</option>)}
                </select>
              </label>
              <label>Note (optional)
                <textarea value={note} maxLength={500} rows={3} onChange={(e) => setNote(e.target.value)} />
              </label>
              <div>
                <button type="submit" disabled={saving}>{saving ? 'Sending...' : 'Send request'}</button>
              </div>
            </form>
          </div>
        )}

        <h2>My requests</h2>
        <div className="card table-scroll">
          <table>
            <thead>
              <tr><th>Sent</th><th>Room type</th><th>Dates</th><th>Note</th><th>Status</th></tr>
            </thead>
            <tbody>
              {items.map((r) => (
                <tr key={r.id}>
                  <td>{formatDateTime(r.createdAt)}</td>
                  <td>{r.roomTypeName ?? 'Any'}</td>
                  <td>{r.startDate} to {r.endDate}</td>
                  <td className="wrap">{r.note ?? '-'}</td>
                  <td><span className={`badge rq-${r.status.toLowerCase()}`}>{r.status}</span></td>
                </tr>
              ))}
              {items.length === 0 && <tr><td colSpan={5} className="muted">No records.</td></tr>}
            </tbody>
          </table>
        </div>
      </main>
    </div>
  )
}
