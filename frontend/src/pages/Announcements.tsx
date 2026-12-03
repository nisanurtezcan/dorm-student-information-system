import { useCallback, useEffect, useState } from 'react'
import { createAnnouncement, deleteAnnouncement, getAnnouncements, updateAnnouncement } from '../api'
import Pager from '../components/Pager'
import { formatDateTime } from '../labels'
import type { AnnouncementItem, PageResult } from '../types'

function AnnouncementModal({ item, onClose, onSaved }: {
  item: AnnouncementItem | null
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
      if (item) await updateAnnouncement(item.id, { title, body })
      else await createAnnouncement({ title, body })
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
        <h2>{item ? 'Edit announcement' : 'New announcement'}</h2>
        <form onSubmit={submit} className="form">
          <label>Title
            <input value={title} maxLength={200} onChange={(e) => setTitle(e.target.value)} required />
          </label>
          <label>Text
            <textarea rows={6} maxLength={4000} value={body} onChange={(e) => setBody(e.target.value)} required />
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

export default function Announcements() {
  const [page, setPage] = useState(0)
  const [data, setData] = useState<PageResult<AnnouncementItem> | null>(null)
  const [error, setError] = useState('')
  const [modal, setModal] = useState<{ item: AnnouncementItem | null } | null>(null)

  const load = useCallback(async () => {
    try {
      setData(await getAnnouncements(page))
      setError('')
    } catch (err) {
      setError((err as Error).message)
    }
  }, [page])

  useEffect(() => { load() }, [load])

  async function remove(a: AnnouncementItem) {
    if (!confirm(`Delete "${a.title}" permanently?`)) return
    setError('')
    try { await deleteAnnouncement(a.id); await load() } catch (err) { setError((err as Error).message) }
  }

  return (
    <div>
      <h1>Announcements</h1>
      <p className="muted">Students see the announcements in their portal, newest first.</p>

      <div className="toolbar">
        <button onClick={() => setModal({ item: null })}>+ New announcement</button>
      </div>

      {error && <p className="error">{error}</p>}

      <div className="card table-scroll">
        <table>
          <thead>
            <tr><th>Title and text</th><th>Posted</th><th>Created by</th><th></th></tr>
          </thead>
          <tbody>
            {data?.items.map((a) => (
              <tr key={a.id}>
                <td className="wrap"><b>{a.title}</b><div className="pre">{a.body}</div></td>
                <td>{formatDateTime(a.createdAt)}</td>
                <td>{a.createdBy ?? '-'}</td>
                <td className="actions">
                  <button className="small" onClick={() => setModal({ item: a })}>Edit</button>
                  <button className="small secondary" onClick={() => remove(a)}>Delete</button>
                </td>
              </tr>
            ))}
            {data && data.items.length === 0 && <tr><td colSpan={4} className="muted">No announcements yet.</td></tr>}
          </tbody>
        </table>
      </div>
      {data && <Pager page={data.page} size={data.size} total={data.total} onChange={setPage} />}

      {modal && (
        <AnnouncementModal item={modal.item} onClose={() => setModal(null)}
          onSaved={() => { setModal(null); load() }} />
      )}
    </div>
  )
}
