import { useState } from 'react'
import { payInstallment } from '../api'
import { METHOD_LABEL } from '../labels'
import type { Installment, PaymentMethod } from '../types'

const today = () => new Date().toLocaleDateString('en-CA')

interface Props {
  installment: Installment
  defaultPaidBy: string
  onClose: () => void
  onSaved: () => void
}

export default function PayModal({ installment, defaultPaidBy, onClose, onSaved }: Props) {
  const [paidBy, setPaidBy] = useState(defaultPaidBy)
  const [method, setMethod] = useState<PaymentMethod>('CASH')
  const [paidAt, setPaidAt] = useState(today())
  const [note, setNote] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setSaving(true)
    try {
      await payInstallment(installment.id, { paidBy, method, paidAt, note })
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
        <h2>Mark as paid</h2>
        <p className="muted">
          {installment.periodStart} to {installment.periodEnd} · {installment.amount} · room {installment.roomLabel}
        </p>
        <form onSubmit={handleSubmit} className="form">
          <label>Paid by (person who made the payment)
            <input value={paidBy} onChange={(e) => setPaidBy(e.target.value)} required />
          </label>
          <label>Payment method
            <select value={method} onChange={(e) => setMethod(e.target.value as PaymentMethod)}>
              {Object.entries(METHOD_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </label>
          <label>Payment date
            <input type="date" max={today()} value={paidAt} onChange={(e) => setPaidAt(e.target.value)} required />
          </label>
          <label>Note / receipt no (optional)
            <input value={note} onChange={(e) => setNote(e.target.value)} />
          </label>

          {error && <p className="error">{error}</p>}

          <div className="modal-actions">
            <button type="button" className="secondary" onClick={onClose}>Cancel</button>
            <button type="submit" disabled={saving}>{saving ? 'Saving...' : 'Confirm payment'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}