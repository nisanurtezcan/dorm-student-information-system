import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getMyContracts, getMyInstallments, getMyProfile } from '../api'
import PortalHeader from '../components/PortalHeader'
import { METHOD_LABEL } from '../labels'
import type { Installment, MyContract, Student } from '../types'
import PortalHighlights from '../components/PortalHighlights'

export default function StudentPortal() {
  const [profile, setProfile] = useState<Student | null>(null)
  const [contracts, setContracts] = useState<MyContract[]>([])
  const [installments, setInstallments] = useState<Installment[]>([])
  const [error, setError] = useState('')

  useEffect(() => {
    Promise.all([getMyProfile(), getMyContracts(), getMyInstallments()])
      .then(([p, c, i]) => { setProfile(p); setContracts(c); setInstallments(i) })
      .catch((e) => setError((e as Error).message))
  }, [])

  const current = contracts.find((c) => c.contract.status === 'ACTIVE')
    ?? contracts.find((c) => c.contract.status === 'DRAFT')
  const past = contracts.filter((c) => c !== current)

  const overdue = installments.filter((i) => i.state === 'OVERDUE')
  const overdueTotal = overdue.reduce((sum, i) => sum + i.amount, 0)

  return (
    <div className="portal">
      <PortalHeader />

      <main className="portal-content">
        {error && <p className="error">{error}</p>}
        {profile && <h1>Hello, {profile.firstName}</h1>}
        <PortalHighlights />

        <h2>My room</h2>
        {current ? (
          <div className="card">
            <div className="info-grid">
              <span className="muted">Building</span><span>{current.contract.buildingName}</span>
              <span className="muted">Room</span><span>{current.contract.roomLabel}</span>
              <span className="muted">Floor</span><span>{current.contract.floorNo}</span>
              <span className="muted">Room type</span><span>{current.contract.capacity}-person room</span>
              <span className="muted">Roommates</span>
              <span>{current.roommates.length ? current.roommates.join(', ') : '-'}</span>
              <span className="muted">Contract</span>
              <span>{current.contract.startDate} to {current.contract.endDate}</span>
              <span className="muted">Status</span>
              <span>
                <span className={`badge ct-${current.contract.status.toLowerCase()}`}>{current.contract.status}</span>
                {current.contract.status === 'DRAFT' && <span className="muted"> (not signed yet)</span>}
              </span>
              <span className="muted">Signed on</span><span>{current.contract.signedDate ?? '-'}</span>
              <span className="muted">Monthly rent</span><span>{current.contract.monthlyRent}</span>
              <span className="muted">Deposit</span><span>{current.contract.depositAmount}</span>
            </div>
          </div>
        ) : (
          <div className="card"><p className="muted">You do not have an active contract right now.</p></div>
        )}

        <h2>Rent payments</h2>
        {overdue.length > 0 && (
          <p className="warning">You have {overdue.length} overdue payment(s), total: <b>{overdueTotal}</b></p>
        )}
        <div className="card table-scroll">
          <table>
            <thead>
              <tr><th>Period</th><th>Due date</th><th>Amount</th><th>Status</th><th>Paid on</th><th>Paid by</th><th>Method</th></tr>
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
                </tr>
              ))}
              {installments.length === 0 && (
                <tr><td colSpan={7} className="muted">Your rent schedule appears here once your contract is signed.</td></tr>
              )}
            </tbody>
          </table>
        </div>

        {past.length > 0 && (
          <>
            <h2>Previous contracts</h2>
            <div className="card table-scroll">
              <table>
                <thead><tr><th>Room</th><th>Start</th><th>End</th><th>Status</th></tr></thead>
                <tbody>
                  {past.map((p) => (
                    <tr key={p.contract.id}>
                      <td>{p.contract.roomLabel}</td>
                      <td>{p.contract.startDate}</td>
                      <td>{p.contract.endDate}</td>
                      <td><span className={`badge ct-${p.contract.status.toLowerCase()}`}>{p.contract.status}</span></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </>
        )}

        <h2>Maintenance</h2>
        <div className="card">
          <p>Is there an issue in your room or a common area? <Link className="link" to="/portal/maintenance">Report and track issues</Link></p>
        </div>
      </main>
    </div>
  )
}