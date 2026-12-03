import { useState } from 'react'
import { setRoomStatus } from '../api'
import type { Occupant, Room } from '../types'

interface Props {
  room: Room
  buildingName: string
  occupants: Occupant[]
  date: string
  onClose: () => void
  onChanged: () => void
}

export default function RoomModal({ room, buildingName, occupants, date, onClose, onChanged }: Props) {
  const [reason, setReason] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)

  async function change(active: boolean) {
    setError('')
    setNotice('')
    if (!active && !reason.trim()) { setError('Enter a reason.'); return }
    setBusy(true)
    try {
      const r = await setRoomStatus([room.id], active, reason, date)
      if (!active && r.affectedContracts > 0) {
        setNotice(`${r.affectedContracts} contract(s) affected. See the "Needs relocation" filter on the Contracts page.`)
      }
      setReason('')
      onChanged()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="modal-backdrop">
      <div className="modal">
        <h2>Room {buildingName}-{room.roomNumber}</h2>
        <p className="muted">Floor {room.floorNo} · {room.capacity}-person</p>

        <p>
          Status:{' '}
          {room.active
            ? <span className="badge acc-active">Active</span>
            : <span className="badge ct-terminated">Out of service</span>}
          {!room.active && room.inactiveReason && <span className="muted">: {room.inactiveReason}</span>}
        </p>

        <h3>Occupants on {date}</h3>
        {occupants.length === 0 ? <p className="muted">Empty.</p> : (
          <ul>{occupants.map((o) => <li key={o.contractId}>{o.studentName} <span className="muted">({o.status})</span></li>)}</ul>
        )}

        <div className="form">
          {room.active ? (
            <>
              <label>Reason (out of service from {date})
                <input value={reason} onChange={(e) => setReason(e.target.value)} placeholder="e.g. water damage" />
              </label>
              <button className="secondary" disabled={busy} onClick={() => change(false)}>Mark out of service</button>
            </>
          ) : (
            <button disabled={busy} onClick={() => change(true)}>Reactivate room</button>
          )}
        </div>

        {notice && <p className="warning">{notice}</p>}
        {error && <p className="error">{error}</p>}

        <div className="modal-actions">
          <button className="secondary" onClick={onClose}>Close</button>
        </div>
      </div>
    </div>
  )
}