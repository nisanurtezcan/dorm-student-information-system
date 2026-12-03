import { useState } from 'react'
import { createStudent, resetAccount, sendInvitations, updateStudent } from '../api'
import type { InviteResult, Student, StudentRequest } from '../types'

interface Props {
  student: Student | null // null = new student
  onClose: () => void
  onSaved: (invite?: InviteResult) => void
}

export default function StudentModal({ student, onClose, onSaved }: Props) {
  const [form, setForm] = useState<StudentRequest>({
    firstName: student?.firstName ?? '',
    lastName: student?.lastName ?? '',
    email: student?.email ?? '',
    phone: student?.phone ?? '',
    address: student?.address ?? '',
    studentNo: student?.studentNo ?? '',
    gender: student?.gender ?? null,
  })
  const [sendInvite, setSendInvite] = useState(true)
  const [inviteOnChange, setInviteOnChange] = useState(true)
  const [error, setError] = useState('')
  const [info, setInfo] = useState('')
  const [saving, setSaving] = useState(false)

  const emailChanged = !!student && form.email.trim().toLowerCase() !== student.email

  function set<K extends keyof StudentRequest>(key: K, value: StudentRequest[K]) {
    setForm((f) => ({ ...f, [key]: value }))
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setSaving(true)
    try {
      if (student) {
        const saved = await updateStudent(student.id, form)
        if (saved.warning) alert(saved.warning)
        // If an invitation was sent before, send it again to the new address
        const invite = emailChanged && student.accountStatus === 'INVITED' && inviteOnChange
          ? await sendInvitations([student.id])
          : undefined
        onSaved(invite)
      } else {
        const created = await createStudent(form)
        const invite = sendInvite ? await sendInvitations([created.id]) : undefined
        onSaved(invite)
      }
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSaving(false)
    }
  }

  async function handleResend() {
    if (!student) return
    setError('')
    setInfo('')
    try {
      const result = await sendInvitations([student.id])
      if (result.sent > 0) setInfo('Invitation email sent.')
      else setError(result.failures[0]?.message ?? 'Invitation could not be sent')
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function handleReset() {
    if (!student) return
    if (!confirm('Reset this account? The password and invitation links are deleted and the student cannot sign in until invited again.')) return
    try {
      await resetAccount(student.id)
      alert('The account has been reset. You can correct the email and send a new invitation.')
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <div className="modal-backdrop">
      <div className="modal">
        <h2>{student ? 'Edit student' : 'Add student'}</h2>
        <form onSubmit={handleSubmit} className="form">
          <label>First name
            <input value={form.firstName} onChange={(e) => set('firstName', e.target.value)} required />
          </label>
          <label>Last name
            <input value={form.lastName} onChange={(e) => set('lastName', e.target.value)} required />
          </label>
          <label>Email (the invitation is sent here; also used to sign in)
            <input type="email" value={form.email} onChange={(e) => set('email', e.target.value)} required />
          </label>

          {emailChanged && student?.accountStatus === 'ACTIVE' && (
            <p className="warning">The account is active, so the email cannot be changed directly. Use the "Reset account" button below first.</p>
          )}
          {emailChanged && student?.accountStatus === 'INVITED' && (
            <>
              <p className="warning">If the email changes, the invitation link sent to the old address stops working.</p>
              <label className="checkbox">
                <input type="checkbox" checked={inviteOnChange} onChange={(e) => setInviteOnChange(e.target.checked)} />
                Send an invitation to the new address
              </label>
            </>
          )}

          <label>Phone
            <input value={form.phone} onChange={(e) => set('phone', e.target.value)} />
          </label>
          <label>Address
            <input value={form.address} onChange={(e) => set('address', e.target.value)} />
          </label>
          <label>Student no
            <input value={form.studentNo} onChange={(e) => set('studentNo', e.target.value)} />
          </label>
          <label>Gender
            <select
              value={form.gender ?? ''}
              onChange={(e) => set('gender', e.target.value === '' ? null : (e.target.value as 'MALE' | 'FEMALE'))}
            >
              <option value="">Not set</option>
              <option value="FEMALE">Female</option>
              <option value="MALE">Male</option>
            </select>
          </label>

          {!student && (
            <label className="checkbox">
              <input type="checkbox" checked={sendInvite} onChange={(e) => setSendInvite(e.target.checked)} />
              Send invitation email now (activates the account)
            </label>
          )}

          {student && student.accountStatus !== 'ACTIVE' && (
            <div className="reset-box">
              <button type="button" className="secondary" onClick={handleResend}>
                {student.accountStatus === 'INVITED' ? 'Resend invitation' : 'Send invitation'}
              </button>
            </div>
          )}
          {student && student.accountStatus === 'ACTIVE' && (
            <div className="reset-box">
              <p className="muted">This student's account is active.</p>
              <button type="button" className="secondary" onClick={handleReset}>Reset account</button>
            </div>
          )}

          {info && <p>{info}</p>}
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