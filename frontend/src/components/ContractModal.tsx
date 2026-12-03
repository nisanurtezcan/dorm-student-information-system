import { useEffect, useMemo, useState } from 'react'
import { createContract, getAvailableRooms, getStudents, updateContract } from '../api'
import type { AvailableRoom, Contract, Student } from '../types'

interface Props {
  editing?: Contract //a DRAFT contract to edit; without it a new contract is created
  onClose: () => void
  onSaved: () => void
}

export default function ContractModal({ editing, onClose, onSaved }: Props) {
  const [students, setStudents] = useState<Student[]>([])
  const [studentId, setStudentId] = useState(editing ? String(editing.studentId) : '')
  const [startDate, setStartDate] = useState(editing?.startDate ?? '')
  const [endDate, setEndDate] = useState(editing?.endDate ?? '')
  // '' = standard (room full)
  const [level, setLevel] = useState(editing && editing.occupancyLevel < editing.capacity ? String(editing.occupancyLevel) : '')
  const [mixed, setMixed] = useState(editing?.mixedGender ?? false)
  const [capacityFilter, setCapacityFilter] = useState('')
  const [rooms, setRooms] = useState<AvailableRoom[]>([])
  const [roomId, setRoomId] = useState(editing ? String(editing.roomId) : '')
  const [rent, setRent] = useState(editing ? String(editing.monthlyRent) : '')
  const [deposit, setDeposit] = useState(editing ? String(editing.depositAmount) : '')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    getStudents().then(setStudents).catch((e) => setError((e as Error).message))
  }, [])

  const student = students.find((s) => String(s.id) === studentId)

  const editingId = editing?.id ?? null
  useEffect(() => {
    setRooms([])
    if (!student?.gender || !startDate || !endDate || endDate <= startDate) return
    getAvailableRooms(startDate, endDate, student.gender, level === '' ? null : Number(level), mixed, editingId)
      .then((list) => {
        setRooms(list)
        // keep the selected room only if it is still suitable
        setRoomId((prev) => (list.some((r) => String(r.roomId) === prev) ? prev : ''))
      })
      .catch((e) => setError((e as Error).message))
  }, [student?.id, student?.gender, startDate, endDate, level, mixed, editingId])

  // Price and deposit come from the room type's tier (the manager can change them)
  function selectRoom(id: string) {
    setRoomId(id)
    const r = rooms.find((x) => String(x.roomId) === id)
    if (r) {
      setRent(String(r.monthlyPrice))
      setDeposit(String(r.deposit))
    }
  }

  const capacities = useMemo(() => [...new Set(rooms.map((r) => r.capacity))].sort((a, b) => a - b), [rooms])
  const visibleRooms = rooms.filter((r) => !capacityFilter || String(r.capacity) === capacityFilter)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setSaving(true)
    try {
      const data = {
        studentId: Number(studentId), roomId: Number(roomId), startDate, endDate,
        occupancyLevel: level === '' ? null : Number(level),
        monthlyRent: Number(rent), depositAmount: Number(deposit || 0), allowMixedGender: mixed,
      }
      if (editing) await updateContract(editing.id, data)
      else await createContract(data)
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
        <h2>{editing ? 'Edit draft contract' : 'New contract'}</h2>
        {editing && (
          <p className="muted">
            The contract is not signed yet, so dates, room and prices can still change.
            If a change makes the current room unsuitable, choose another room.
          </p>
        )}
        <form onSubmit={handleSubmit} className="form">
          <label>Student
            <select value={studentId} onChange={(e) => setStudentId(e.target.value)} required disabled={!!editing}>
              <option value="">Select...</option>
              {students.map((s) => (
                <option key={s.id} value={s.id} disabled={!s.gender}>
                  {s.firstName} {s.lastName}{!s.gender ? ' (gender missing)' : ''}
                </option>
              ))}
            </select>
          </label>
          <label>Start date
            <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} required />
          </label>
          <label>End date
            <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} required />
          </label>
          <label>People in the room (price tier)
            <select value={level} onChange={(e) => setLevel(e.target.value)}>
              <option value="">Standard (room full)</option>
              {[1, 2, 3, 4, 5, 6, 7].map((n) => (
                <option key={n} value={n}>{n === 1 ? 'Alone (1 person)' : `${n} people per room`}</option>
              ))}
            </select>
          </label>
          <label className="checkbox">
            <input type="checkbox" checked={mixed} onChange={(e) => setMixed(e.target.checked)} />
            Allow mixed-gender room (e.g. siblings).
          </label>
          <label>Room size (beds)
            <select value={capacityFilter} onChange={(e) => setCapacityFilter(e.target.value)}>
              <option value="">All</option>
              {capacities.map((c) => <option key={c} value={c}>{c}-person</option>)}
            </select>
          </label>
          <label>Room (only suitable rooms are listed)
            <select value={roomId} onChange={(e) => selectRoom(e.target.value)} required>
              <option value="">Select...</option>
              {visibleRooms.map((r) => (
                <option key={r.roomId} value={r.roomId}>
                  {r.label} · {r.roomTypeName} · floor {r.floorNo} · priced for {r.level} of {r.capacity} beds
                  {r.mixed ? ' · mixed gender' : ''}
                </option>
              ))}
            </select>
          </label>
          {student && startDate && endDate && rooms.length === 0 && (
            <p className="muted">No suitable room for this gender and tier in these dates (or the tier has no price yet).</p>
          )}
          <label>Monthly rent (from the room type tier; you can change it)
            <input type="number" min={0} step="0.01" value={rent} onChange={(e) => setRent(e.target.value)} required />
          </label>
          <p className="muted">
            Rent is charged per calendar month. A partial first or last month is charged by days stayed
            (monthly rent / 30 per day; the start date and the last day both count).
          </p>
          <label>Deposit (from the room type tier; you can change it)
            <input type="number" min={0} step="0.01" value={deposit} onChange={(e) => setDeposit(e.target.value)} />
          </label>
          {error && <p className="error">{error}</p>}
          <div className="modal-actions">
            <button type="button" className="secondary" onClick={onClose}>Cancel</button>
            <button type="submit" disabled={saving}>{saving ? 'Saving...' : editing ? 'Save changes' : 'Create (draft)'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}