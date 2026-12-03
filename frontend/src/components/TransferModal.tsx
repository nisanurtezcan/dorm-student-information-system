import { useEffect, useState } from 'react'
import { getAvailableRooms, transferContract } from '../api'
import type { AvailableRoom, Contract } from '../types'

const today = () => new Date().toLocaleDateString('en-CA')

interface Props {
  contract: Contract
  onClose: () => void
  onSaved: () => void
}

export default function TransferModal({ contract, onClose, onSaved }: Props) {
  const isDraft = contract.status === 'DRAFT'
  const minDate = contract.startDate
  const maxDate = contract.endDate
  const initial = today() < minDate ? minDate : today() > maxDate ? maxDate : today()

  const [date, setDate] = useState(initial)
  const [rooms, setRooms] = useState<AvailableRoom[]>([])
  const [roomId, setRoomId] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const from = isDraft ? contract.startDate : date

  useEffect(() => {
    setRoomId('')
    setRooms([])
    if (!contract.studentGender || !from || from > contract.endDate) return
    getAvailableRooms(from, contract.endDate, contract.studentGender, contract.occupancyLevel, contract.mixedGender)
      .then((list) => setRooms(list.filter((r) => r.roomId !== contract.roomId)))
      .catch((e) => setError((e as Error).message))
  }, [from, contract])

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setSaving(true)
    try {
      await transferContract(contract.id, Number(roomId), date)
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="modal-backdrop">
      <div className="modal">
        <h2>{isDraft ? 'Change room' : 'Move to another room'}</h2>
        <p className="muted">
          {contract.studentName} · currently in {contract.roomLabel}
          {!contract.roomActive && ' (out of service)'}
        </p>
        <p className="muted">
          {isDraft
            ? 'The contract is not signed yet: only the room changes.'
            : date === contract.startDate
              ? 'The move date is the start date: only the room on this contract changes.'
              : 'The old contract runs until the day before the move; a new contract with the same terms is opened for the new room.'}
        </p>

        <form onSubmit={handleSubmit} className="form">
          {!isDraft && (
            <label>Move date (first day in new room)
              <input type="date" min={minDate} max={maxDate} value={date}
                onChange={(e) => setDate(e.target.value)} required />
            </label>
          )}

          <label>New room (suitable rooms only)
            <select value={roomId} onChange={(e) => setRoomId(e.target.value)} required>
              <option value="">Select...</option>
              {rooms.map((r) => (
                <option key={r.roomId} value={r.roomId}>
                  {r.label} · floor {r.floorNo} · {r.capacity}-person · {r.freeBeds} free
                </option>
              ))}
            </select>
          </label>
          {rooms.length === 0 && <p className="muted">No suitable room was found for these dates.</p>}

          {error && <p className="error">{error}</p>}

          <div className="modal-actions">
            <button type="button" className="secondary" onClick={onClose}>Cancel</button>
            <button type="submit" disabled={saving || !roomId}>{saving ? 'Saving...' : 'Confirm'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}