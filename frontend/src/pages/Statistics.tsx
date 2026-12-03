import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { getDebtReport, getStudentCounts } from '../api'
import { money } from '../format'
import type { DebtBucket, DebtFilter, DebtReport, DebtorRow, GenderCount, StudentCounts } from '../types'

const FILTERS: { key: DebtFilter; label: string }[] = [
  { key: 'ALL', label: 'All overdue' },
  { key: 'ONE_MONTH', label: '1 month overdue' },
  { key: 'TWO_MONTHS', label: '2 months overdue' },
  { key: 'OVER_TWO_MONTHS', label: 'More than 2 months overdue' },
]

// Prevents spreadsheet formula injection when the file is opened in Excel
function csvCell(v: string | number | null): string {
  let s = v === null ? '' : String(v)
  if (/^[=+\-@\t\r]/.test(s)) s = `'${s}`
  return `"${s.replace(/"/g, '""')}"`
}

function exportCsv(rows: DebtorRow[]) {
  const header = ['Student', 'Student no', 'Phone', 'Email', 'Status', 'Months overdue',
    'Total debt', 'Oldest due date', 'Days overdue']
  const lines = [
    header.map(csvCell).join(';'),
    ...rows.map((r) => [r.name, r.studentNo, r.phone, r.email, r.status, r.monthsOverdue,
      r.totalDebt, r.oldestDueDate, r.daysOverdue].map(csvCell).join(';')),
  ]
  const blob = new Blob(['\uFEFF' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `overdue-${new Date().toLocaleDateString('en-CA')}.csv`
  a.click()
  URL.revokeObjectURL(url)
}

export default function Statistics() {
  const [filter, setFilter] = useState<DebtFilter>('ALL')
  const [search, setSearch] = useState('')
  const [report, setReport] = useState<DebtReport | null>(null)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    try {
      setReport(await getDebtReport(filter))
      setError('')
    } catch (err) {
      setError((err as Error).message)
    }
  }, [filter])

  useEffect(() => { load() }, [load])

  const [counts, setCounts] = useState<StudentCounts | null>(null)
  useEffect(() => {
    getStudentCounts().then(setCounts).catch((err) => setError((err as Error).message))
  }, [])

  const rows = useMemo(() => {
    const q = search.trim().toLowerCase()
    const list = report?.debtors ?? []
    return q ? list.filter((r) => [r.name, r.studentNo ?? '', r.email].some((v) => v.toLowerCase().includes(q))) : list
  }, [report, search])

  const listTotal = rows.reduce((sum, r) => sum + r.totalDebt, 0)
  const s = report?.summary

  // Clicking the active card goes back to "all"
  const pick = (key: DebtFilter) => setFilter((prev) => (prev === key && key !== 'ALL' ? 'ALL' : key))

  const card = (key: DebtFilter, title: string, b: DebtBucket) => (
    <div className={`summary-card ${filter === key ? 'active' : ''}`} onClick={() => pick(key)}>
      <div className="muted small">{title}</div>
      <b>{money(b.amount)}</b>
      <div className="small">{b.students} {b.students === 1 ? 'student' : 'students'}</div>
    </div>
  )

  const countRow = (label: string, c: GenderCount, bold = false) => (
    <tr>
      <td>{bold ? <b>{label}</b> : label}</td>
      <td>{bold ? <b>{c.total}</b> : c.total}</td>
      <td>{c.female}</td>
      <td>{c.male}</td>
      <td>{c.genderNotSet}</td>
    </tr>
  )

  return (
    <div>
      <h1>Statistics</h1>

      <h2>Students</h2>
      <p className="muted">
        All registered students, counted from the database. Active = has a signed contract (also one that starts
        later), Prospect = registered but no signed stay yet, Former = has left the dorm.
      </p>
      {counts && (
        <div className="card table-scroll">
          <table>
            <thead>
              <tr><th>Students</th><th>Total</th><th>Female</th><th>Male</th><th>Gender not set</th></tr>
            </thead>
            <tbody>
              {countRow('All registered', counts.all, true)}
              {countRow('Active', counts.active)}
              {countRow('Prospect', counts.prospect)}
              {countRow('Former', counts.former)}
            </tbody>
          </table>
        </div>
      )}

      <h2>Overdue rent</h2>
      <p className="muted">
        Overdue debt = rent installments that are unpaid and past their due date. "Months overdue" is the number of such
        installments for a student. Former residents who left with unpaid rent are included.
      </p>

      {s && (
        <div className="summary-cards">
          {card('ALL', 'Total overdue debt', s.total)}
          {card('ONE_MONTH', '1 month overdue', s.oneMonth)}
          {card('TWO_MONTHS', '2 months overdue', s.twoMonths)}
          {card('OVER_TWO_MONTHS', 'More than 2 months overdue', s.overTwoMonths)}
        </div>
      )}

      <div className="toolbar">
        <select value={filter} onChange={(e) => setFilter(e.target.value as DebtFilter)}>
          {FILTERS.map((f) => <option key={f.key} value={f.key}>{f.label}</option>)}
        </select>
        <input className="search" placeholder="Search name, student no, email..."
          value={search} onChange={(e) => setSearch(e.target.value)} />
        <button className="secondary" disabled={rows.length === 0} onClick={() => exportCsv(rows)}>Export CSV</button>
      </div>

      {error && <p className="error">{error}</p>}

      <div className="card table-scroll">
        <table>
          <thead>
            <tr>
              <th>Student</th><th>Student no</th><th>Phone</th><th>Email</th><th>Status</th>
              <th>Months overdue</th><th>Total debt</th><th>Oldest due date</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={r.studentId} className={r.monthsOverdue > 2 ? 'row-warning' : ''}>
                <td><Link className="link" to={`/students/${r.studentId}`}>{r.name}</Link></td>
                <td>{r.studentNo ?? '-'}</td>
                <td>{r.phone ?? '-'}</td>
                <td>{r.email}</td>
                <td><span className={`badge ${r.status.toLowerCase()}`}>{r.status}</span></td>
                <td>{r.monthsOverdue}</td>
                <td><b>{money(r.totalDebt)}</b></td>
                <td>{r.oldestDueDate} <span className="muted">({r.daysOverdue} days)</span></td>
              </tr>
            ))}
            {report && rows.length === 0 && <tr><td colSpan={8} className="muted">No overdue students for this filter.</td></tr>}
          </tbody>
          {rows.length > 0 && (
            <tfoot>
              <tr><td colSpan={6}><b>Total of the list ({rows.length} students)</b></td><td colSpan={2}><b>{money(listTotal)}</b></td></tr>
            </tfoot>
          )}
        </table>
      </div>
    </div>
  )
}