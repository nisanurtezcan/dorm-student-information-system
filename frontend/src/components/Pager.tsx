interface Props {
  page: number
  size: number
  total: number
  onChange: (page: number) => void
}

export default function Pager({ page, size, total, onChange }: Props) {
  const pages = Math.max(1, Math.ceil(total / size))
  return (
    <div className="pager">
      <button className="small secondary" disabled={page <= 0} onClick={() => onChange(page - 1)}>Previous</button>
      <span>Page {page + 1} / {pages} · {total} total</span>
      <button className="small secondary" disabled={page + 1 >= pages} onClick={() => onChange(page + 1)}>Next</button>
    </div>
  )
}