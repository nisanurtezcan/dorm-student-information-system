import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { getDorm, getOccupancy, setRoomStatus } from '../api'
import RoomModal from '../components/RoomModal'
import type { Building, Dorm, Occupant } from '../types'

const today = () => new Date().toLocaleDateString('en-CA')

export default function BuildingView() {
  const navigate = useNavigate()

  const [dorm, setDorm] = useState<Dorm | null>(null)
  const [loading, setLoading] = useState(true)
  const [date, setDate] = useState(today())
  const [occupants, setOccupants] = useState<Occupant[]>([])
  const [error, setError] = useState('')
  const [selectedRoomId, setSelectedRoomId] = useState<number | null>(null)

  const refresh = useCallback(async () => {
    try {
      const [d, o] = await Promise.all([getDorm(), getOccupancy(date)])
      setDorm(d)
      setOccupants(o)
      setError('')
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setLoading(false)
    }
  }, [date])

  useEffect(() => { refresh() }, [refresh])

  const byRoom = useMemo(() => {
    const map = new Map<number, Occupant[]>()
    occupants.forEach((o) => map.set(o.roomId, [...(map.get(o.roomId) ?? []), o]))
    return map
  }, [occupants])

  const selected = useMemo(() => {
    if (!dorm || selectedRoomId === null) return null
    for (const b of dorm.buildings) {
      const room = b.rooms.find((r) => r.id === selectedRoomId)
      if (room) return { room, building: b }
    }
    return null
  }, [dorm, selectedRoomId])

  async function bulkStatus(b: Building, active: boolean) {
    const targets = b.rooms.filter((r) => r.active !== active)
    if (targets.length === 0) return
    let reason = ''
    if (!active) {
      reason = prompt(`Building ${b.name} (${targets.length} rooms) will be out of service from ${date}. Reason:`) ?? ''
      if (!reason.trim()) return
    } else if (!confirm(`Reactivate ${targets.length} rooms in building ${b.name}?`)) {
      return
    }
    try {
      const r = await setRoomStatus(targets.map((x) => x.id), active, reason, date)
      if (!active) {
        alert(`${r.changed} rooms out of service. Affected contracts: ${r.affectedContracts}. `
          + 'See the "Needs relocation" filter on the Contracts page.')
      }
      await refresh()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  if (loading) return <p>Loading...</p>
  if (!dorm) return <p>No dorm structure found. It is loaded by the database setup.</p>

  return (
    <div>
      <h1>Building View</h1>
      <p>{dorm.name}</p>

      <div className="date-row">
        <label>Occupancy on:
          <input type="date" value={date} onChange={(e) => setDate(e.target.value)} />
        </label>
      </div>

      <div className="legend">
        <span><i className="bed" /> empty bed</span>
        <span><i className="bed filled" /> occupied</span>
        <span><i className="bed draft" /> draft (unsigned)</span>
        <span><i className="bed blocked" /> blocked (sole use)</span>
      </div>
      <div className="legend">
        <span><i className="room-swatch" /> empty room</span>
        <span><i className="room-swatch partial" /> partly occupied room</span>
        <span><i className="room-swatch full" /> full room</span>
        <span><i className="room-swatch inactive" /> out of service</span>
      </div>
      <p>
        Click a bed to open the student page. Click a room for details and out-of-service settings.
      </p>
      {error && <p className="error">{error}</p>}

      {dorm.buildings.map((b) => {
        const floors = Array.from({ length: b.floorCount }, (_, i) => b.floorCount - i) // top floor first
        const hasInactive = b.rooms.some((r) => !r.active)
        const hasActive = b.rooms.some((r) => r.active)
        return (
          <div className="building" key={b.id}>
            <div className="building-head">
              <h2>Building {b.name}</h2>
              <div>
                {hasActive && <button className="small secondary" onClick={() => bulkStatus(b, false)}>Out of service</button>}{' '}
                {hasInactive && <button className="small secondary" onClick={() => bulkStatus(b, true)}>Reactivate</button>}
              </div>
            </div>

            {floors.map((f) => (
              <div className="floor" key={f}>
                <div className="floor-label">Floor {f}</div>
                <div className="rooms">
                  {b.rooms.filter((r) => r.floorNo === f).map((r) => {
                    const occ = byRoom.get(r.id) ?? []
                    const limit = occ.length ? Math.min(r.capacity, ...occ.map((x) => x.level)) : r.capacity
                    const state = !r.active ? 'inactive'
                      : occ.length === 0 ? 'empty'
                      : occ.length >= limit ? 'full' : 'partial'
                    return (
                      <div className={`room ${state} clickable`} key={r.id}
                        title={r.active ? `Room ${b.name}-${r.roomNumber}` : `Out of service: ${r.inactiveReason ?? ''}`}
                        onClick={() => setSelectedRoomId(r.id)}>
                        <div className="room-number">{b.name}-{r.roomNumber}</div>
                        <div className="beds">
                          {Array.from({ length: r.capacity }, (_, i) => {
                            const o = occ[i]
                            const cls = !o ? (i >= limit ? 'bed blocked' : 'bed')
                              : o.status === 'DRAFT' ? 'bed draft'
                              : 'bed filled'
                            return (
                              <i key={i} className={`${cls} ${o ? 'clickable' : ''}`}
                                title={o ? `${o.studentName} (${o.status})` : 'Empty bed'}
                                onClick={(e) => {
                                  if (!o) return
                                  e.stopPropagation()
                                  navigate(`/students/${o.studentId}`)
                                }} />
                            )
                          })}
                        </div>
                      </div>
                    )
                  })}
                </div>
              </div>
            ))}
          </div>
        )
      })}

      {selected && (
        <RoomModal
          room={selected.room}
          buildingName={selected.building.name}
          occupants={byRoom.get(selected.room.id) ?? []}
          date={date}
          onClose={() => setSelectedRoomId(null)}
          onChanged={refresh}
        />
      )}
    </div>
  )
}
