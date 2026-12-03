import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { cancelContract, getContracts, signContract, terminateContract } from '../api'
import ContractModal from '../components/ContractModal'
import TransferModal from '../components/TransferModal'
import type { Contract, ContractStatus } from '../types'
import { roommatesText } from '../labels'

const today = () => new Date().toLocaleDateString('en-CA')
const STATUSES: ContractStatus[] = ['DRAFT', 'ACTIVE', 'TRANSFERRED', 'TERMINATED', 'COMPLETED', 'CANCELLED']

const needsRelocation = (c: Contract) =>
  !c.roomActive && (c.status === 'DRAFT' || c.status === 'ACTIVE') && c.endDate >= today()

// A roommate of another gender in a room that is not marked mixed gender (e.g. after a gender correction).
// The manager resolves it by editing the draft or moving the student; nothing changes automatically.
const genderConflict = (c: Contract) =>
  (c.status === 'DRAFT' || c.status === 'ACTIVE') && !c.mixedGender &&
  c.roommates.some((r) => r.gender !== c.studentGender)

export default function Contracts() {
  const [contracts, setContracts] = useState<Contract[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [modalOpen, setModalOpen] = useState(false)
  const [transferring, setTransferring] = useState<Contract | null>(null)
  const [editing, setEditing] = useState<Contract | null>(null)
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('')
  const [onlyRelocation, setOnlyRelocation] = useState(false)
  const [onlyGender, setOnlyGender] = useState(false)

  const load = useCallback(async () => {
    try {
      setContracts(await getContracts())
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { load() }, [load])

  const relocationCount = contracts.filter(needsRelocation).length
  const genderCount = contracts.filter(genderConflict).length

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase()
    return contracts.filter((c) =>
      (!statusFilter || c.status === statusFilter) &&
      (!onlyRelocation || needsRelocation(c)) &&
      (!onlyGender || genderConflict(c)) &&
      (!q || [c.studentName, c.roomLabel, c.buildingName, c.startDate, c.endDate, c.status]
        .some((v) => v.toLowerCase().includes(q)))
    )
  }, [contracts, search, statusFilter, onlyRelocation, onlyGender])

  async function run(action: () => Promise<unknown>) {
    setError('')
    try {
      await action()
      await load()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  function handleSign(c: Contract) {
    // Late signing is allowed, but the manager is told that past months will be charged
    const late = c.startDate < today()
      ? `\nThe start date (${c.startDate}) has already passed. Installments from the start date will be created and may already be overdue.`
      : ''
    if (confirm(`Mark the contract of ${c.studentName} as signed today?${late}`)) {
      run(() => signContract(c.id))
    }
  }

  function handleTerminate(c: Contract) {
    const date = prompt(
      `Terminate the contract of ${c.studentName}.\n` +
      'Move-out date (YYYY-MM-DD): the last day the student stays. The bed is free from the next day.\n' +
      `A date on or before the start date (${c.startDate}) cancels the contract instead.` +
      (c.transferredFromId
        ? '\nThis student changed rooms: the stay ends on this date in whichever room the student was in that day.'
        : ''),
      today())
    if (date) run(() => terminateContract(c.id, date.trim()))
  }

  function handleCancel(c: Contract) {
    if (confirm(`Cancel the draft contract of ${c.studentName}?`)) {
      run(() => cancelContract(c.id))
    }
  }

  return (
    <div>
      <h1>Contracts</h1>
      <p className="muted">A contract is created as DRAFT (the bed is reserved). It becomes ACTIVE when signed.</p>

      {relocationCount > 0 && (
        <p className="warning">
          {relocationCount} contract(s) are in a room that is out of service. Use the "Move" button to relocate the students.
        </p>
      )}

      {genderCount > 0 && (
        <p className="warning">
          {genderCount} contract(s) share a room with a student of another gender. Use "Edit" (draft) or "Move" (signed)
          to place the student in a suitable room.
        </p>
      )}

      <div className="toolbar">
        <input className="search" placeholder="Search student, room, building, date, status..."
          value={search} onChange={(e) => setSearch(e.target.value)} />
        <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
          <option value="">All statuses</option>
          {STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
        </select>
        <label className="checkbox inline">
          <input type="checkbox" checked={onlyRelocation} onChange={(e) => setOnlyRelocation(e.target.checked)} />
          Needs relocation
        </label>
        <label className="checkbox inline">
          <input type="checkbox" checked={onlyGender} onChange={(e) => setOnlyGender(e.target.checked)} />
          Gender conflict
        </label>
        <button onClick={() => setModalOpen(true)}>+ New contract</button>
      </div>

      {error && <p className="error">{error}</p>}

      {loading ? (
        <p>Loading...</p>
      ) : (
        <div className="card table-scroll">
          <table>
            <thead>
              <tr>
                <th>Student</th><th>Room</th><th>Roommates</th><th>Start</th><th>End</th>
                <th>Rent</th><th>Deposit</th><th>Status</th><th>Signed</th><th></th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((c) => (
                <tr key={c.id} className={needsRelocation(c) || genderConflict(c) ? 'row-warning' : ''}>
                  <td><Link className="link" to={`/students/${c.studentId}`}>{c.studentName}</Link></td>
                  <td>
                    {c.roomLabel} <span className="muted">({c.capacity}-person)</span>
                    {c.occupancyLevel < c.capacity && (
                      <span className="badge ct-transferred"> {c.occupancyLevel === 1 ? 'sole use' : `${c.occupancyLevel} per room`}</span>
                    )}
                    {c.mixedGender && <span className="badge mixed"> mixed gender</span>}
                    {!c.roomActive && <span className="badge ct-terminated"> out of service</span>}
                    {genderConflict(c) && <span className="badge ct-terminated"> gender conflict</span>}
                  </td>
                  <td className="wrap">{roommatesText(c.roommates)}</td>

                  <td>{c.startDate}</td>
                  <td>{c.endDate}</td>
                  <td>{c.monthlyRent}</td>
                  <td>{c.depositAmount}</td>
                  <td>
                    <span className={`badge ct-${c.status.toLowerCase()}`}>{c.status}</span>
                    {c.transferredFromId && <span className="muted"> (moved)</span>}
                    {c.status === 'DRAFT' && c.startDate < today() && (
                      <span className="badge ct-terminated"> start date passed</span>
                    )}
                  </td>
                  <td>{c.signedDate ?? '-'}</td>
                  <td className="actions">
                    {c.status === 'DRAFT' && (
                      <>
                        <button className="small" onClick={() => handleSign(c)}>Sign</button>
                        <button className="small secondary" onClick={() => setEditing(c)}>Edit</button>
                        <button className="small secondary" onClick={() => handleCancel(c)}>Cancel</button>
                      </>
                    )}
                    {c.status === 'ACTIVE' && (
                      <>
                        <button className="small secondary" onClick={() => setTransferring(c)}>Move</button>
                        <button className="small secondary" onClick={() => handleTerminate(c)}>Terminate</button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
              {filtered.length === 0 && (
                <tr><td colSpan={10} className="muted">No results found.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      )}

      {modalOpen && (
        <ContractModal onClose={() => setModalOpen(false)} onSaved={() => { setModalOpen(false); load() }} />
      )}
      {editing && (
        <ContractModal editing={editing} onClose={() => setEditing(null)}
          onSaved={() => { setEditing(null); load() }} />
      )}
      {transferring && (
        <TransferModal contract={transferring} onClose={() => setTransferring(null)}
          onSaved={() => { setTransferring(null); load() }} />
      )}
    </div>
  )
}