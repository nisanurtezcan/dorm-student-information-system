import type { ImportError, InviteFailure } from '../types'

export interface ResultData {
  created?: number
  sent?: number
  failures: InviteFailure[]
  importErrors: ImportError[]
}

export default function ResultDialog({ data, onClose }: { data: ResultData; onClose: () => void }) {
  return (
    <div className="modal-backdrop">
      <div className="modal">
        <h2>Result</h2>

        {data.created !== undefined && <p>{data.created} student(s) added.</p>}
        {data.sent !== undefined && <p>{data.sent} invitation email(s) sent.</p>}

        {data.importErrors.length > 0 && (
          <>
            <p className="error">
              No students were imported. Fix the rows below and upload the file again.
            </p>
            <h3>Rows with errors ({data.importErrors.length})</h3>
            <ul className="error-list">
              {data.importErrors.map((e, i) => <li key={i}>Row {e.row}: {e.message}</li>)}
            </ul>
          </>
        )}

        {data.failures.length > 0 && (
          <>
            <h3>Invitations that could not be sent ({data.failures.length})</h3>
            <ul className="error-list">
              {data.failures.map((f) => <li key={f.studentId}>{f.name}: {f.message}</li>)}
            </ul>
          </>
        )}

        <div className="modal-actions">
          <button onClick={onClose}>Close</button>
        </div>
      </div>
    </div>
  )
}