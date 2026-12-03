import { useEffect, useState } from 'react'
import { confirmAssignment, getDorm, previewAssignment } from '../api'
import type { Dorm, PreviewResponse } from '../types'
import { levelLabel } from '../labels'

interface Props {
  requestIds: number[]
  onClose: () => void
  onDone: (created: number) => void
}

export default function AssignModal({ requestIds, onClose, onDone }: Props) {
  const [dorm, setDorm] = useState<Dorm | null>(null)
  const [buildingIds, setBuildingIds] = useState<Set<number>>(new Set())
  const [floorsText, setFloorsText] = useState('')
  const [preview, setPreview] = useState<PreviewResponse | null>(null)
  const [included, setIncluded] = useState<Set<number>>(new Set())
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    getDorm().then(setDorm).catch((e) => setError((e as Error).message))
  }, [])

  // A preview belongs to the settings it was made with: changing a setting removes it,
  // so an old proposal can never be confirmed by mistake.
  function clearPreview() {
    setPreview(null)
    setIncluded(new Set())
  }

  function toggleBuilding(id: number) {
    clearPreview()
    setBuildingIds((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id); else next.add(id)
      return next
    })
  }

  async function generate() {
    setError('')
    setBusy(true)
    try {
      const floorNos = floorsText.split(',').map((x) => Number(x.trim())).filter((n) => Number.isInteger(n) && n > 0)
      const p = await previewAssignment({ requestIds, buildingIds: [...buildingIds], floorNos })
      setPreview(p)
      setIncluded(new Set(p.placements.map((x) => x.requestId)))
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  // Roommates placed together (same unitNo) are selected and removed together, so a group is never split.
  function toggleIncluded(id: number) {
    if (!preview) return
    const unitNo = preview.placements.find((p) => p.requestId === id)?.unitNo
    const group = preview.placements.filter((p) => p.unitNo === unitNo).map((p) => p.requestId)
    setIncluded((prev) => {
      const next = new Set(prev)
      const add = !next.has(id)
      group.forEach((g) => (add ? next.add(g) : next.delete(g)))
      return next
    })
  }

  const groupSize = (unitNo: number) => preview?.placements.filter((p) => p.unitNo === unitNo).length ?? 0
  const hasGroups = preview?.placements.some((p) => groupSize(p.unitNo) > 1) ?? false

  async function confirm() {
    if (!preview) return
    setError('')
    setBusy(true)
    try {
      const items = preview.placements.filter((p) => included.has(p.requestId))
        .map((p) => ({ requestId: p.requestId, roomId: p.roomId }))
      const r = await confirmAssignment(items)
      onDone(r.created)
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="modal-backdrop">
      <div className="modal xl">
        <h2>Auto-assign {requestIds.length} request(s)</h2>

        <div className="assign-scope">
          <div>
            <div className="muted small">Scope: buildings (none selected = whole dorm)</div>
            {dorm?.buildings.map((b) => (
              <label className="checkbox inline" key={b.id}>
                <input type="checkbox" checked={buildingIds.has(b.id)} onChange={() => toggleBuilding(b.id)} />
                Building {b.name}
              </label>
            ))}
          </div>
          <label>Floors (e.g. 1,2,3, empty = all)
            <input value={floorsText} onChange={(e) => { clearPreview(); setFloorsText(e.target.value) }} />
          </label>
        </div>

        <div className="toolbar">
          {!preview && <button disabled={busy} onClick={() => generate()}>Generate preview</button>}
        </div>

        {error && <p className="error">{error}</p>}

        {preview && (
          <>
            {preview.warnings.length > 0 && (
              <div className="warning"><ul>{preview.warnings.map((w, i) => <li key={i}>{w}</li>)}</ul></div>
            )}
            <div className="card table-scroll">
              <table>
                <thead>
                  <tr><th></th><th>Room</th><th>Type</th><th>Student</th><th>Dates</th><th>Mode</th><th>Rent</th><th>Deposit</th></tr>
                </thead>
                <tbody>
                  {preview.placements.map((p) => (
                    <tr key={p.requestId}>
                      <td><input type="checkbox" checked={included.has(p.requestId)} onChange={() => toggleIncluded(p.requestId)} /></td>
                      <td>{p.roomLabel} <span className="muted">fl. {p.floorNo}</span></td>
                      <td>{p.roomTypeName}</td>
                      <td>{p.studentName}{groupSize(p.unitNo) > 1 && <span className="muted"> (group {p.unitNo})</span>}</td>
                      <td>{p.startDate} to {p.endDate}</td>
                      <td>{levelLabel(p.level)}</td>
                      <td>{p.monthlyRent}</td>
                      <td>{p.depositAmount}</td>
                    </tr>
                  ))}
                  {preview.placements.length === 0 && <tr><td colSpan={8} className="muted">No placements could be made.</td></tr>}
                </tbody>
              </table>
            </div>
            {hasGroups && <p className="muted small">Students in the same group are roommates. They are selected and removed together.</p>}

            {preview.unplaced.length > 0 && (
              <>
                <h3>Could not be placed ({preview.unplaced.length})</h3>
                <ul className="error-list">
                  {preview.unplaced.map((u) => <li key={u.requestId}>{u.studentName}: {u.reason}</li>)}
                </ul>
              </>
            )}
          </>
        )}

        <div className="modal-actions">
          <button className="secondary" onClick={onClose}>Close</button>
          {preview && (
            <button disabled={busy || included.size === 0} onClick={confirm}>
              Confirm {included.size} assignment(s) and create draft contracts
            </button>
          )}
        </div>
      </div>
    </div>
  )
}