import { useCallback, useEffect, useState } from 'react'
import { createInfoItem, deleteInfoItem, getInfoItems, updateInfoItem } from '../api'
import { formatDateTime } from '../labels'
import type { InfoItem } from '../types'

function InfoModal({ item, onClose, onSaved }: {
  item: InfoItem | null
  onClose: () => void
  onSaved: () => void
}) {
  const [title, setTitle] = useState(item?.title ?? '')
  const [body, setBody] = useState(item?.body ?? '')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setSaving(true)
    try {
      if (item) await updateInfoItem(item.id, { title, body })
      else await createInfoItem({ title, body })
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
        <h2>{item ? 'Edit item' : 'Add item'}</h2>
        <form onSubmit={submit} className="form">
          <label>Title
            <input value={title} maxLength={200} onChange={(e) => setTitle(e.target.value)} required />
          </label>
          <label>Text
            <textarea rows={7} maxLength={4000} value={body} onChange={(e) => setBody(e.target.value)} required />
            <span className="muted small">{body.length} / 4000 · plain text, line breaks are kept</span>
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

export default function InfoRules() {
  const [items, setItems] = useState<InfoItem[]>([])
  const [error, setError] = useState('')
  const [modal, setModal] = useState<{ item: InfoItem | null } | null>(null)

  const load = useCallback(async () => {
    try { setItems(await getInfoItems()); setError('') } catch (err) { setError((err as Error).message) }
  }, [])
  useEffect(() => { load() }, [load])

  async function remove(i: InfoItem) {
    if (!confirm(`Delete "${i.title}"?`)) return
    setError('')
    try { await deleteInfoItem(i.id); await load() } catch (err) { setError((err as Error).message) }
  }

  return (
    <div>
      <h1>General Info & Rules</h1>
      <p className="muted">Students see these items read-only in their portal, in the order they were added.</p>

      <div className="toolbar">
        <button onClick={() => setModal({ item: null })}>+ Add item</button>
      </div>
      {error && <p className="error">{error}</p>}

      <div className="stack">
        {items.map((i) => (
          <div className="info-card" key={i.id}>
            <div className="info-card-head">
              <h3>{i.title}</h3>
              <div className="actions">
                <button className="small" onClick={() => setModal({ item: i })}>Edit</button>
                <button className="small secondary" onClick={() => remove(i)}>Delete</button>
              </div>
            </div>
            <div className="pre">{i.body}</div>
            <div className="meta">Updated {formatDateTime(i.updatedAt)}</div>
          </div>
        ))}
        {items.length === 0 && (
          <p className="muted">Nothing yet. Example: reception hours, rent payment, quiet hours, visitors, fire safety.</p>
        )}
      </div>

      {modal && (
        <InfoModal item={modal.item} onClose={() => setModal(null)}
          onSaved={() => { setModal(null); load() }} />
      )}
    </div>
  )
}
