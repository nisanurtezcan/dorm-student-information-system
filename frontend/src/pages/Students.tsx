import { Link } from 'react-router-dom'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { getStudents, importStudents, sendInvitations } from '../api'
import ResultDialog, { type ResultData } from '../components/ResultDialog'
import StudentModal from '../components/StudentModal'
import type { InviteResult, Student } from '../types'

const ACCOUNT_LABEL = { NOT_INVITED: 'Not invited', INVITED: 'Invited', ACTIVE: 'Active' } as const

export default function Students() {
  const [students, setStudents] = useState<Student[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [search, setSearch] = useState('')
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Student | null>(null)
  const [result, setResult] = useState<ResultData | null>(null)
  const [busy, setBusy] = useState(false)
  const [selected, setSelected] = useState<Set<number>>(new Set())
  const [inviteAfterImport, setInviteAfterImport] = useState(false)
  const fileInput = useRef<HTMLInputElement>(null)
  const [tab, setTab] = useState<'CURRENT' | 'FORMER' | 'ALL'>('CURRENT')

  const load = useCallback(async () => {
    try {
      setStudents(await getStudents())
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { load() }, [load])

    const filtered = useMemo(() => {
    const q = search.trim().toLowerCase()
    return students.filter((s) =>
      (tab === 'ALL' || (tab === 'FORMER' ? s.status === 'FORMER' : s.status !== 'FORMER')) &&
      (!q || [s.firstName, s.lastName, s.email, s.phone ?? '', s.studentNo ?? '']
        .some((v) => v.toLowerCase().includes(q)))
    )
  }, [students, search, tab])

  const selectable = filtered.filter((s) => s.accountStatus !== 'ACTIVE')
  const allSelected = selectable.length > 0 && selectable.every((s) => selected.has(s.id))

  function toggle(id: number) {
    setSelected((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id); else next.add(id)
      return next
    })
  }

  function toggleAll() {
    setSelected(allSelected ? new Set() : new Set(selectable.map((s) => s.id)))
  }

  function inviteToResult(r: InviteResult, extra: Partial<ResultData> = {}): ResultData {
    return { sent: r.sent, failures: r.failures, importErrors: [], ...extra }
  }

  async function handleSendSelected() {
    setBusy(true)
    setError('')
    try {
      const r = await sendInvitations([...selected])
      setResult(inviteToResult(r))
      setSelected(new Set())
      await load()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  async function handleFile(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    setBusy(true)
    setError('')
    try {
      const imported = await importStudents(file)
      if (inviteAfterImport && imported.studentIds.length > 0) {
        const r = await sendInvitations(imported.studentIds)
        setResult(inviteToResult(r, { created: imported.created, importErrors: imported.errors }))
      } else {
        setResult({ created: imported.created, failures: [], importErrors: imported.errors })
      }
      await load()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  function openAdd() { setEditing(null); setModalOpen(true) }
  function openEdit(s: Student) { setEditing(s); setModalOpen(true) }

  async function handleSaved(invite?: InviteResult) {
    setModalOpen(false)
    await load()
    if (invite) setResult(inviteToResult(invite))
  }

  const missingGender = students.filter((s) => !s.gender).length

  return (
    <div>
      <h1>Students</h1>
      <p className="muted">Students staying in the dorm. An account becomes active after the invitation email is sent and the student sets a password.</p>
      <div className="tabs">
        {(['CURRENT', 'FORMER', 'ALL'] as const).map((t) => (
          <button key={t} className={tab === t ? 'tab active' : 'tab'} onClick={() => setTab(t)}>
            {t === 'CURRENT' ? 'Current (prospect + active)' : t === 'FORMER' ? 'Former residents' : 'All'}
          </button>
        ))}
      </div>
      <div className="toolbar">
        <input
          className="search"
          placeholder="Search name, email, phone, student no..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <>
          <button onClick={openAdd}>+ Add student</button>
          <button className="secondary" onClick={() => fileInput.current?.click()} disabled={busy}>
            Import CSV / Excel
          </button>
          <label className="checkbox inline">
            <input type="checkbox" checked={inviteAfterImport} onChange={(e) => setInviteAfterImport(e.target.checked)} />
            Send invitations after import
          </label>
          <input ref={fileInput} type="file" accept=".csv,.xlsx" hidden onChange={handleFile} />
        </>
      </div>

      <div className="toolbar">
        <button onClick={handleSendSelected} disabled={busy || selected.size === 0}>
          {busy ? 'Working...' : `Send invitations (${selected.size})`}
        </button>
      </div>

      {error && <p className="error">{error}</p>}
      {missingGender > 0 && (
        <p className="warning">
          {missingGender} student(s) have no gender set. It is required for room assignment; complete it with Edit.
        </p>
      )}

      {loading ? (
        <p>Loading...</p>
      ) : (
        <div className="card table-scroll">
          <table>
            <thead>
              <tr>
                <th><input type="checkbox" checked={allSelected} onChange={toggleAll} /></th>
                <th>Name</th><th>Email</th><th>Phone</th><th>Student no</th>
                <th>Gender</th><th>Stay status</th><th>Account</th><th></th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((s) => (
                <tr key={s.id}>
                  <td>
                    <input
                      type="checkbox"
                      disabled={s.accountStatus === 'ACTIVE'}
                      checked={selected.has(s.id)}
                      onChange={() => toggle(s.id)}
                    />
                  </td>
                  <td><Link className="link" to={`/students/${s.id}`}>{s.firstName} {s.lastName}</Link></td>
                  <td>{s.email}</td>
                  <td>{s.phone ?? '-'}</td>
                  <td>{s.studentNo ?? '-'}</td>
                  <td>{s.gender ?? '-'}</td>
                  <td><span className={`badge ${s.status.toLowerCase()}`}>{s.status}</span></td>
                  <td><span className={`badge acc-${s.accountStatus.toLowerCase()}`}>{ACCOUNT_LABEL[s.accountStatus]}</span></td>
                  <td><button className="small" onClick={() => openEdit(s)}>Edit</button></td>
                </tr>
              ))}
              {filtered.length === 0 && (
                <tr><td colSpan={9} className="muted">No students yet.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      )}

      {modalOpen && (
        <StudentModal student={editing} onClose={() => setModalOpen(false)} onSaved={handleSaved} />
      )}
      {result && <ResultDialog data={result} onClose={() => setResult(null)} />}
    </div>
  )
}