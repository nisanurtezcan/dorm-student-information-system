import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { deleteStudent, getContracts, getInstallments, getStudent, unpayInstallment } from '../api'
import PayModal from '../components/PayModal'
import StudentModal from '../components/StudentModal'
import type { Contract, Installment, InviteResult, Student } from '../types'
import StudentMaintenanceList from '../components/StudentMaintenanceList'
import { METHOD_LABEL, roommatesText } from '../labels'

export default function StudentDetail() {
  const { id } = useParams()
  const studentId = Number(id)
  const navigate = useNavigate()

  const [student, setStudent] = useState<Student | null>(null)
  const [contracts, setContracts] = useState<Contract[]>([])
  const [installments, setInstallments] = useState<Installment[]>([])
  const [loadError, setLoadError] = useState('')
  const [actionError, setActionError] = useState('')
  const [deleteError, setDeleteError] = useState('')
  const [notice, setNotice] = useState('')
  const [editing, setEditing] = useState(false)
  const [paying, setPaying] = useState<Installment | null>(null)

  const load = useCallback(async () => {
    try {
      const [s, c, i] = await Promise.all([
        getStudent(studentId), getContracts(studentId), getInstallments(studentId),
      ])
      setStudent(s)
      setContracts(c)
      setInstallments(i)
    } catch (err) {
      setLoadError((err as Error).message)
    }
  }, [studentId])

  useEffect(() => { load() }, [load])

  function handleSaved(invite?: InviteResult) {
    setEditing(false)
    setNotice(invite ? `${invite.sent} invitation email(s) sent.` : '')
    load()
  }

  async function handleDelete() {
    if (!student) return
    if (!confirm(`Delete ${student.firstName} ${student.lastName} and all their records permanently? This cannot be undone.`)) return
    setDeleteError('')
    try {
      await deleteStudent(student.id)
      navigate('/students', { replace: true })
    } catch (err) {
      setDeleteError((err as Error).message)
    }
  }

  async function handleUndo(i: Installment) {
    if (!confirm('Undo this payment record? If the contract has ended early or was cancelled, '
      + 'the installment is shortened or cancelled to match it.')) return
    setActionError('')
    try {
      await unpayInstallment(i.id)
      await load()
    } catch (err) {
      setActionError((err as Error).message)
    }
  }

  if (loadError) return <p className="error">{loadError}</p>
  if (!student) return <p>Loading...</p>
  const todayIso = new Date().toLocaleDateString('en-CA')
  const currentContract = contracts.find(
    (c) => (c.status === 'ACTIVE' || c.status === 'DRAFT') && c.endDate >= todayIso)
  const overdue = installments.filter((i) => i.state === 'OVERDUE')
  const overdueTotal = overdue.reduce((sum, i) => sum + i.amount, 0)

  return (
    <div>
      <p><Link className="link" to="/students">Back to Students</Link></p>
      <h1>{student.firstName} {student.lastName}</h1>
      {notice && <p>{notice}</p>}

      <div className="card">
        <div className="info-grid">
          <span className="muted">Email</span><span>{student.email}</span>
          <span className="muted">Phone</span><span>{student.phone ?? '-'}</span>
          <span className="muted">Address</span><span>{student.address ?? '-'}</span>
          <span className="muted">Student no</span><span>{student.studentNo ?? '-'}</span>
          <span className="muted">Gender</span><span>{student.gender ?? '-'}</span>
          <span className="muted">Stay status</span>
          <span><span className={`badge ${student.status.toLowerCase()}`}>{student.status}</span></span>
          <span className="muted">Account</span>
          <span><span className={`badge acc-${student.accountStatus.toLowerCase()}`}>{student.accountStatus}</span></span>
        </div>
        <div className="toolbar">
          <button onClick={() => setEditing(true)}>Edit</button>
          <button className="secondary" onClick={handleDelete}>Delete student</button>
        </div>
        {deleteError && <p className="error">{deleteError}</p>}
      </div>

            {currentContract && (
        <>
          <h2>Current roommates</h2>
          <div className="card">
            {currentContract.roommates.length === 0 ? (
              <p className="muted">No roommates right now ({currentContract.roomLabel}).</p>
            ) : (
              <ul>
                {currentContract.roommates.map((r) => (
                  <li key={r.studentId}>
                    <Link className="link" to={`/students/${r.studentId}`}>{r.name}</Link>{' '}
                    <span className="muted">({r.gender ?? '-'}) · {r.startDate} to {r.endDate}</span>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </>
      )}
      <h2>Contracts</h2>
      <div className="card table-scroll">
        <table>
          <thead>
            <tr><th>Room</th><th>Roommates</th><th>Start</th><th>End</th><th>Rent</th><th>Deposit</th><th>Status</th><th>Signed</th></tr>
          </thead>
          <tbody>
            {contracts.map((c) => (
              <tr key={c.id}>
                <td>{c.roomLabel} <span className="muted">({c.capacity}-person)</span></td>
                <td className="wrap">{roommatesText(c.roommates)}</td>
                <td>{c.startDate}</td>
                <td>{c.endDate}</td>
                <td>{c.monthlyRent}</td>
                <td>{c.depositAmount}</td>
                <td>
                  <span className={`badge ct-${c.status.toLowerCase()}`}>{c.status}</span>
                  {c.transferredFromId && <span className="muted"> (moved)</span>}
                </td>
                <td>{c.signedDate ?? '-'}</td>
              </tr>
            ))}
            {contracts.length === 0 && <tr><td colSpan={8} className="muted">This student has no contracts.</td></tr>}
          </tbody>
        </table>
      </div>

      <h2>Rent payments</h2>
      {overdue.length > 0 && (
        <p className="warning">
          {overdue.length} overdue installment(s), total debt: <b>{overdueTotal}</b>
        </p>
      )}
      {actionError && <p className="error">{actionError}</p>}
      <div className="card table-scroll">
        <table>
          <thead>
            <tr>
              <th>Period</th><th>Due date</th><th>Amount</th><th>Status</th>
              <th>Paid on</th><th>Paid by</th><th>Method</th><th>Received by</th><th>Room</th><th></th>
            </tr>
          </thead>
          <tbody>
            {installments.map((i) => (
              <tr key={i.id}>
                <td>{i.periodStart} to {i.periodEnd}</td>
                <td>{i.dueDate}</td>
                <td>{i.amount}</td>
                <td>{i.state}</td>
                <td>{i.paidAt ?? '-'}</td>
                <td>{i.paidBy ?? '-'}</td>
                <td>{i.method ? METHOD_LABEL[i.method] : '-'}</td>
                <td>{i.receivedBy ?? '-'}</td>
                <td>{i.roomLabel}</td>
                <td className="actions">
                  {(i.state === 'PENDING' || i.state === 'OVERDUE') && (
                    <button className="small" onClick={() => setPaying(i)}>Mark paid</button>
                  )}
                  {i.state === 'PAID' && (
                    <button className="small secondary" onClick={() => handleUndo(i)}>Undo</button>
                  )}
                </td>
              </tr>
            ))}
            {installments.length === 0 && (
              <tr><td colSpan={10} className="muted">The rent schedule is created when the contract is signed.</td></tr>
            )}
          </tbody>
        </table>
      </div>

      <h2>Maintenance reports</h2>
      <StudentMaintenanceList studentId={studentId} />

      {editing && <StudentModal student={student} onClose={() => setEditing(false)} onSaved={handleSaved} />}
      {paying && (
        <PayModal
          installment={paying}
          defaultPaidBy={`${student.firstName} ${student.lastName}`}
          onClose={() => setPaying(null)}
          onSaved={() => { setPaying(null); load() }}
        />
      )}
    </div>
  )
}