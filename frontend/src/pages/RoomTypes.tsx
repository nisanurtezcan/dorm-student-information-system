import { useCallback, useEffect, useState } from 'react'
import { createRoomType, deleteRoomType, getRoomTypes, updateRoomType } from '../api'
import type { PriceTier, RoomType } from '../types'

interface TierRow {
  occupants: number
  enabled: boolean
  monthlyPrice: string
  deposit: string
}

function tierName(occupants: number, capacity: number): string {
  if (occupants === capacity) return `${occupants} people (full room, standard)`
  return occupants === 1 ? '1 person (alone)' : `${occupants} people`
}

function buildRows(capacity: number, existing: PriceTier[]): TierRow[] {
  return Array.from({ length: capacity }, (_, i) => {
    const occupants = i + 1
    const found = existing.find((p) => p.occupants === occupants)
    return {
      occupants,
      enabled: occupants === capacity || !!found,
      monthlyPrice: found ? String(found.monthlyPrice) : '',
      deposit: found ? String(found.deposit) : '',
    }
  })
}

const toTiers = (rows: TierRow[]): PriceTier[] =>
  rows.filter((r) => r.enabled).map((r) => ({
    occupants: r.occupants,
    monthlyPrice: Number(r.monthlyPrice || 0),
    deposit: Number(r.deposit || 0),
  }))

export default function RoomTypes() {
  const [types, setTypes] = useState<RoomType[]>([])
  const [error, setError] = useState('')
  const [open, setOpen] = useState(false)
  const [editing, setEditing] = useState<RoomType | null>(null)
  const [name, setName] = useState('')
  const [capacity, setCapacity] = useState(2)
  const [description, setDescription] = useState('')
  const [rows, setRows] = useState<TierRow[]>(buildRows(2, []))
  const [formError, setFormError] = useState('')

  const load = useCallback(async () => {
    try { setTypes(await getRoomTypes()) } catch (e) { setError((e as Error).message) }
  }, [])
  useEffect(() => { load() }, [load])

  function openNew() {
    setEditing(null); setName(''); setCapacity(2); setDescription('')
    setRows(buildRows(2, [])); setFormError(''); setOpen(true)
  }

  function openEdit(t: RoomType) {
    setEditing(t); setName(t.name); setCapacity(t.capacity); setDescription(t.description ?? '')
    setRows(buildRows(t.capacity, t.prices)); setFormError(''); setOpen(true)
  }

  function changeCapacity(n: number) {
    const cap = Math.min(Math.max(n || 1, 1), 8)
    setCapacity(cap)
    setRows(buildRows(cap, toTiers(rows)))
  }

  function patchRow(i: number, patch: Partial<TierRow>) {
    setRows((prev) => prev.map((r, idx) => (idx === i ? { ...r, ...patch } : r)))
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setFormError('')
    const form = { name, capacity, description, prices: toTiers(rows) }
    try {
      if (editing) await updateRoomType(editing.id, form)
      else await createRoomType(form)
      setOpen(false)
      await load()
    } catch (err) { setFormError((err as Error).message) }
  }

  async function remove(t: RoomType) {
    if (!confirm(`Delete "${t.name}"?`)) return
    setError('')
    try { await deleteRoomType(t.id); await load() } catch (err) { setError((err as Error).message) }
  }

  return (
    <div>
      <h1>Room Types</h1>
      <p>
        Define room types and, for each, the monthly price (per person) and deposit by how many people stay in the room.
        The full-room tier is the standard one. Extra tiers (alone, 2 people...) are optional: a tier that is not
        defined cannot be booked. A contract for a lower tier keeps the remaining beds closed.
      </p>
      <div className="toolbar"><button onClick={openNew}>+ Add room type</button></div>
      {error && <p className="error">{error}</p>}

      <div className="card table-scroll">
        <table>
          <thead>
            <tr><th>Name</th><th>Beds</th><th>Prices (monthly / deposit) by people in room</th><th>Rooms</th><th>Description</th><th></th></tr>
          </thead>
          <tbody>
            {types.map((t) => (
              <tr key={t.id}>
                <td>{t.name}</td>
                <td>{t.capacity}</td>
                <td className="wrap">
                  {t.prices.map((p) => (
                    <div key={p.occupants}>
                      <b>{p.occupants}</b>: {p.monthlyPrice} / {p.deposit}
                    </div>
                  ))}
                </td>
                <td>{t.roomCount}</td>
                <td className="wrap">{t.description ?? '-'}</td>
                <td className="actions">
                  <button className="small" onClick={() => openEdit(t)}>Edit</button>
                  <button className="small secondary" onClick={() => remove(t)}>Delete</button>
                </td>
              </tr>
            ))}
            {types.length === 0 && <tr><td colSpan={6} className="muted">No room types yet.</td></tr>}
          </tbody>
        </table>
      </div>

      {open && (
        <div className="modal-backdrop">
          <div className="modal wide">
            <h2>{editing ? 'Edit room type' : 'Add room type'}</h2>
            <form onSubmit={submit} className="form">
              <label>Name
                <input value={name} maxLength={100} onChange={(e) => setName(e.target.value)} required />
              </label>
              <label>Beds per room {editing && editing.roomCount > 0 && <span>(cannot change while rooms use this type)</span>}
                <input type="number" min={1} max={8} value={capacity}
                  disabled={!!editing && editing.roomCount > 0}
                  onChange={(e) => changeCapacity(Number(e.target.value))} />
              </label>
              <label>Description (fridge, private bathroom...)
                <input value={description} maxLength={500} onChange={(e) => setDescription(e.target.value)} />
              </label>

              <div>Prices by number of people staying in the room (per person, monthly)</div>
              <table className="tier-table">
                <thead><tr><th></th><th>Tier</th><th>Monthly price</th><th>Deposit</th></tr></thead>
                <tbody>
                  {rows.map((r, i) => (
                    <tr key={r.occupants}>
                      <td>
                        <input type="checkbox" checked={r.enabled} disabled={r.occupants === capacity}
                          onChange={(e) => patchRow(i, { enabled: e.target.checked })} />
                      </td>
                      <td>{tierName(r.occupants, capacity)}</td>
                      <td>
                        <input type="number" min={0} step="0.01" value={r.monthlyPrice} disabled={!r.enabled}
                          required={r.enabled} onChange={(e) => patchRow(i, { monthlyPrice: e.target.value })} />
                      </td>
                      <td>
                        <input type="number" min={0} step="0.01" value={r.deposit} disabled={!r.enabled}
                          required={r.enabled} onChange={(e) => patchRow(i, { deposit: e.target.value })} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>

              {formError && <p className="error">{formError}</p>}
              <div className="modal-actions">
                <button type="button" className="secondary" onClick={() => setOpen(false)}>Cancel</button>
                <button type="submit">Save</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}