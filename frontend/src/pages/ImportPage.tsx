import { useState } from 'react'
import { api, type ImportResult, type ImportRow, messageOf, type PastImport, type SwimEvent, useLoad } from '../api'
import { count, courseNames, eventName, formatDay } from '../format'
import { Confirm, ErrorNote, Field, Form, Loaded } from '../ui'

const statusNames: Record<ImportRow['status'], string> = {
  OK: 'New',
  DUPLICATE: 'Already saved',
  PROBLEM: 'Problem',
}

export function ImportPage() {
  const events = useLoad<SwimEvent[]>('/events')
  const past = useLoad<PastImport[]>('/imports')
  const [file, setFile] = useState<File>()
  const [checked, setChecked] = useState<ImportResult>()
  const [error, setError] = useState('')
  const [saved, setSaved] = useState('')
  const [undoing, setUndoing] = useState<PastImport>()
  // A new key empties the file box, so the same file can be chosen again after a fix.
  const [inputKey, setInputKey] = useState(0)

  function upload(path: string, chosen: File) {
    const body = new FormData()
    body.append('file', chosen)
    return api<ImportResult>('POST', path, body)
  }

  async function check(chosen: File) {
    setChecked(undefined)
    setSaved('')
    setError('')
    setFile(chosen)
    try {
      setChecked(await upload('/imports/check', chosen))
    } catch (e) {
      setError(messageOf(e))
    } finally {
      setInputKey((k) => k + 1)
    }
  }

  const number = (status: ImportRow['status']) => checked?.rows.filter((r) => r.status === status).length ?? 0
  const fresh = number('OK')

  return (
    <>
      <h1>Import results</h1>
      <section>
        <p>
          Choose a CSV file with one swim per row. Nothing is saved until you've seen what's in it.{' '}
          <a href="/results-template.csv" download>
            Download an example file
          </a>
        </p>
        <Field label="Results file" hint="Swimmers must already be in the club. Dates look like 2026-03-14.">
          {(p) => (
            <input
              {...p}
              key={inputKey}
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => {
                const chosen = e.target.files?.[0]
                if (chosen) void check(chosen)
              }}
            />
          )}
        </Field>
        <ErrorNote>{error}</ErrorNote>
        {saved && <p role="status">{saved}</p>}
      </section>

      {checked && file && (
        <section>
          <h2>{file.name}</h2>
          <p role="status">
            {count(fresh, 'new time')}, {number('DUPLICATE').toLocaleString()} already saved,{' '}
            {count(number('PROBLEM'), 'row')} with a problem
          </p>
          {fresh > 0 && (
            <Form
              submit={`Save ${count(fresh, 'time')}`}
              onCancel={() => setChecked(undefined)}
              action={async () => {
                const result = await upload('/imports', file)
                setChecked(undefined)
                setSaved(`Saved ${count(result.rows.filter((r) => r.status === 'OK').length, 'time')} from ${file.name}.`)
                past.reload()
              }}
            >
              {number('PROBLEM') > 0 && (
                <p className="quiet">Rows with a problem are skipped. You can fix them and import the file again.</p>
              )}
            </Form>
          )}
          <Rows rows={checked.rows} events={events.data ?? []} />
        </section>
      )}

      <section>
        <h2>Past imports</h2>
        <Loaded from={past}>
          {(list) =>
            list.length === 0 ? (
              <p className="quiet">Nothing imported yet.</p>
            ) : (
              <ul className="rows">
                {list.map((i) => (
                  <li key={i.id}>
                    <div>
                      <strong>{i.fileName}</strong>
                      <span className="quiet">
                        {count(i.timeCount, 'time')}, {new Date(i.importedAt).toLocaleString()}
                        {i.importedBy && `, ${i.importedBy}`}
                      </span>
                    </div>
                    <button type="button" onClick={() => setUndoing(i)} aria-label={`Undo ${i.fileName}`}>
                      Undo
                    </button>
                  </li>
                ))}
              </ul>
            )
          }
        </Loaded>
      </section>

      {undoing && (
        <Confirm
          title="Undo this import?"
          confirm={`Delete ${count(undoing.timeCount, 'time')}`}
          onClose={() => setUndoing(undefined)}
          action={async () => {
            await api('DELETE', `/imports/${undoing.id}`)
            setUndoing(undefined)
            setSaved('')
            past.reload()
          }}
        >
          This deletes the times that came from {undoing.fileName}. Other times stay.
        </Confirm>
      )}
    </>
  )
}

function Rows({ rows, events }: { rows: ImportRow[]; events: SwimEvent[] }) {
  // Problems come first, since they are what the coach needs to act on.
  const order = { PROBLEM: 0, OK: 1, DUPLICATE: 2 }
  const sorted = rows.toSorted((a, b) => order[a.status] - order[b.status] || a.line - b.line)
  const shown = sorted.slice(0, 200)
  return (
    <div className="scroll">
      <table>
        <thead>
          <tr>
            <th>Row</th>
            <th>Status</th>
            <th>Swimmer</th>
            <th>Swim</th>
            <th>Time</th>
          </tr>
        </thead>
        <tbody>
          {shown.map((r) => {
            const event = events.find((e) => e.id === r.eventId)
            return (
              <tr key={r.line}>
                <td className="time">{r.line}</td>
                <td>
                  <span className={r.status === 'PROBLEM' ? 'badge problem' : r.status === 'OK' ? 'badge' : 'quiet'}>
                    {statusNames[r.status]}
                  </span>
                </td>
                <td>{r.swimmerName}</td>
                {r.problem ? (
                  <td colSpan={2}>{r.problem}</td>
                ) : (
                  <>
                    <td>
                      {event && `${eventName(event)}, ${courseNames[event.course]}, `}
                      {r.swumOn && formatDay(r.swumOn)}
                    </td>
                    <td className="time">{r.time}</td>
                  </>
                )}
              </tr>
            )
          })}
        </tbody>
      </table>
      {rows.length > shown.length && (
        <p className="quiet">Showing the first {shown.length} of {rows.length.toLocaleString()} rows.</p>
      )}
    </div>
  )
}
