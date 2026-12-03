import { useEffect, useState } from 'react'
import { createHousingRequest, getRoomTypes, getStudents, updateHousingRequest } from '../api'
import type { HousingRequestItem, RoomType, Student } from '../types'

interface Props {
  item: HousingRequestItem | null
  onClose: () => void
  onSaved: () => void
}

export default function RequestModal({ item, onClose, onSaved }: Props) {
  const [students, setStudents] = useState<Student[]>([])
  const [types, setTypes] = useState<RoomType[]>([])
  const [studentId, setStudentId] = useState(item ? String(item.studentId) : '')
  const [startDate, setStartDate] = useState(item?.startDate ?? '')
  const [endDate, setEndDate] = useState(item?.endDate ?? '')
  const [roomTypeId, setRoomTypeId] = useState(item?.roomTypeId ? String(item.roomTypeId) : '')
  const [level, setLevel] = useState(item?.occupancyLevel ? String(item.occupancyLevel) : '')
  const [roommateIds, setRoommateIds] = useState<number[]>(item?.roommateIds ?? [])
  const [note, setNote] = useState(item?.note ?? '')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    Promise.all([getStudents(), getRoomTypes()])
      .then(([s, t]) => { setStudents(s); setTypes(t) })
      .catch((e) => setError((e as Error).message))
  }, [])

  const alone = level === '1'
  const student = students.find((s) => String(s.id) === studentId)
  const byId = new Map(students.map((s) => [s.id, s]))
  const candidates = students.filter((s) =>
    s.gender && s.gender === student?.gender && s.id !== student?.id && !roommateIds.includes(s.id))
  const typeOptions = level === '' ? types : types.filter((t) => t.prices.some((p) => p.occupants === Number(level)))

  function changeLevel(v: string) {
    setLevel(v)
    setRoomTypeId('')
    if (v === '1') setRoommateIds([])
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setSaving(true)
    const form = {
      studentId: Number(studentId), startDate, endDate,
      roomTypeId: roomTypeId ? Number(roomTypeId) : null,
      occupancyLevel: level === '' ? null : Number(level),
      roommateStudentIds: alone ? [] : roommateIds,
      note,
    }
    try {
      if (item) await updateHousingRequest(item.id, form)
      else await createHousingRequest(form)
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
        <h2>{item ? 'Edit request' : 'New housing request'}</h2>
        {item?.createdByStudent && (
          <p className="muted">Sent by the student on {item.createdAt.slice(0, 10)}. Check the dates and, if the note asks for it, add the roommates.</p>
        )}
        <form onSubmit={handleSubmit} className="form">
          <label>Student
            <select value={studentId} disabled={!!item} onChange={(e) => { setStudentId(e.target.value); setRoommateIds([]) }} required>
              <option value="">Select...</option>
              {students.map((s) => (
                <option key={s.id} value={s.id} disabled={!s.gender}>
                  {s.firstName} {s.lastName}{!s.gender ? ' (gender missing)' : ''}
                </option>
              ))}
            </select>
          </label>
          <label>Stay from
            <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} required />
          </label>
          <label>Stay until
            <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} required />
          </label>
          <label>People in the room (price tier)
            <select value={level} onChange={(e) => changeLevel(e.target.value)}>
              <option value="">Standard (room full)</option>
              {[1, 2, 3, 4, 5, 6, 7].map((n) => (
                <option key={n} value={n}>{n === 1 ? 'Alone (1 person)' : `${n} people per room`}</option>
              ))}
            </select>
          </label>
          <label>Preferred room type
            <select value={roomTypeId} onChange={(e) => setRoomTypeId(e.target.value)}>
              <option value="">Any</option>
              {typeOptions.map((t) => <option key={t.id} value={t.id}>{t.name} ({t.capacity} beds)</option>)}
            </select>
          </label>

          {!alone && (
            <div>
              <div className="muted small">Wants to stay with (dates may differ, they only need to overlap)</div>
              <div className="chips">
                {roommateIds.map((id) => (
                  <span className="chip" key={id}>
                    {byId.get(id) ? `${byId.get(id)!.firstName} ${byId.get(id)!.lastName}` : `#${id}`}
                    <button type="button" onClick={() => setRoommateIds(roommateIds.filter((x) => x !== id))}>Remove</button>
                  </span>
                ))}
              </div>
              <select value="" disabled={!student} onChange={(e) => e.target.value && setRoommateIds([...roommateIds, Number(e.target.value)])}>
                <option value="">+ add roommate…</option>
                {candidates.map((s) => <option key={s.id} value={s.id}>{s.firstName} {s.lastName}</option>)}
              </select>
            </div>
          )}

          {item?.createdByStudent ? (
            <div>
              <div className="muted small">Student's note (cannot be changed)</div>
              <div>{item.note ?? '-'}</div>
            </div>
          ) : (
            <label>Note
              <input value={note} maxLength={500} onChange={(e) => setNote(e.target.value)} />
            </label>
          )}

          {error && <p className="error">{error}</p>}
          <div className="modal-actions">
            <button type="button" className="secondary" onClick={onClose}>Cancel</button>
            <button type="submit" disabled={saving}>{saving ? 'Saving...' : 'Save'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}