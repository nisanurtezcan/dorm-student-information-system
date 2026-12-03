import { useCallback, useEffect, useState } from 'react'
import { createBedding, deleteBedding, getBedding, updateBedding } from '../api'
import Pager from '../components/Pager'
import { formatDate } from '../labels'
import type { BeddingItem, PageResult } from '../types'

const today = () => new Date().toLocaleDateString('en-CA')

function BeddingModal({ item, onClose, onSaved }: {
  item: BeddingItem | null
  onClose: () => void
  onSaved: (message: string) => void
}) {
  const [date, setDate] = useState(item?.date ?? today())
  const [note, setNote] = useState(item?.note ?? '')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setSaving(true)
    const form = { date, note }
    try {
      if (item) await updateBedding(item.id, form)
      else await createBedding(form)
      onSaved(item ? 'Saved.' : 'Date added.')
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="modal-backdrop">
      <div className="modal">
        <h2>{item ? 'Edit bedding change date' : 'Add bedding change date'}</h2>
        <form onSubmit={submit} className="form">
          <label>Date
            <input type="date" value={date} onChange={(e) => setDate(e.target.value)} required />
          </label>
          <label>Note (optional, e.g. where to hand in the dirty linen)
            <input value={note} maxLength={500} onChange={(e) => setNote(e.target.value)} />
          </label>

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

export default function BeddingDates() {

  const [when, setWhen] = useState<'UPCOMING' | 'PAST'>('UPCOMING')
  const [page, setPage] = useState(0)
  const [data, setData] = useState<PageResult<BeddingItem> | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [modal, setModal] = useState<{ item: BeddingItem | null } | null>(null)

  const load = useCallback(async () => {
    try {
      setData(await getBedding(when, page))
      setError('')
    } catch (err) {
      setError((err as Error).message)
    }
  }, [when, page])

  useEffect(() => { load() }, [load])

  async function remove(b: BeddingItem) {
    if (!confirm(`Delete ${formatDate(b.date)}?`)) return
    setError('')
    try { await deleteBedding(b.id); await load() } catch (err) { setError((err as Error).message) }
  }

  return (
    <div>
      <h1>Bedding Change Dates</h1>
      <p>
        Bedding change dates apply to the whole dormitory. Students see the dates that fall within their contract.
      </p>

      <div className="toolbar">
        <div className="tabs">
          <button className={when === 'UPCOMING' ? 'tab active' : 'tab'} onClick={() => { setWhen('UPCOMING'); setPage(0) }}>Upcoming</button>
          <button className={when === 'PAST' ? 'tab active' : 'tab'} onClick={() => { setWhen('PAST'); setPage(0) }}>Past</button>
        </div>
        <button onClick={() => setModal({ item: null })}>+ Add date</button>
      </div>

      {notice && <p>{notice}</p>}
      {error && <p className="error">{error}</p>}

      <div className="card table-scroll">
        <table>
          <thead><tr><th>Date</th><th>Note</th><th></th></tr></thead>
          <tbody>
            {data?.items.map((b) => (
              <tr key={b.id}>
                <td>{formatDate(b.date)}</td>
                <td className="wrap">{b.note ?? '-'}</td>
                <td className="actions">
                  <>
                    <button className="small" onClick={() => setModal({ item: b })}>Edit</button>
                    <button className="small secondary" onClick={() => remove(b)}>Delete</button>
                  </>
                </td>
              </tr>
            ))}
            {data && data.items.length === 0 && <tr><td colSpan={3}>Nothing here.</td></tr>}
          </tbody>
        </table>
      </div>
      {data && <Pager page={data.page} size={data.size} total={data.total} onChange={setPage} />}

      {modal && (
        <BeddingModal item={modal.item} onClose={() => setModal(null)}
          onSaved={(m) => { setModal(null); setNotice(m); load() }} />
      )}
    </div>
  )
}