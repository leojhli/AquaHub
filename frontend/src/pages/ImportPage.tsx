import { type ReactNode, useState } from 'react'
import { useSearchParams } from 'react-router'
import { api, type ImportRow, messageOf, type PastImport, type RosterRow, type SwimEvent, useLoad } from '../api'
import { count, courseNames, eventName, formatDay } from '../format'
import { Confirm, ErrorNote, Field, Form, Loaded } from '../ui'

export function ImportPage() {
  const [params, setParams] = useSearchParams()
  const swimmers = params.get('of') === 'swimmers'
  return (
    <>
      <div className="title">
        <h1>Import</h1>
        <a className="button" href="/api/times.csv" download>
          Download all times
        </a>
      </div>
      <div className="actions">
        <button type="button" aria-pressed={!swimmers} onClick={() => setParams({}, { replace: true })}>
          Results
        </button>
        <button type="button" aria-pressed={swimmers} onClick={() => setParams({ of: 'swimmers' }, { replace: true })}>
          Swimmers
        </button>
      </div>
      {swimmers ? <SwimmersImport /> : <ResultsImport />}
    </>
  )
}

function SwimmersImport() {
  return (
    <Upload<RosterRow>
      path="/swimmers/import"
      noun="swimmer"
      example="/swimmers-template.csv"
      intro="Choose a CSV file with one swimmer per row. Groups that don't exist yet are created."
      hint="A login needs a consent date and who gave consent. You can add those later."
      heads={['Swimmer', 'Birth year', 'Group']}
      cells={(r) => [r.swimmerName, r.birthYear, r.groupName || 'None']}
    />
  )
}

function ResultsImport() {
  const events = useLoad<SwimEvent[]>('/events')
  const past = useLoad<PastImport[]>('/imports')
  const [undoing, setUndoing] = useState<PastImport>()
  return (
    <>
      <Upload<ImportRow>
        path="/imports"
        noun="time"
        example="/results-template.csv"
        intro="Choose a CSV file with one swim per row."
        hint="Swimmers must already be in the club. Dates look like 2026-03-14."
        heads={['Swimmer', 'Swim', 'Time']}
        cells={(r) => {
          const event = events.data?.find((e) => e.id === r.eventId)
          return [
            r.swimmerName,
            `${event ? `${eventName(event)}, ${courseNames[event.course]}, ` : ''}${r.swumOn ? formatDay(r.swumOn) : ''}`,
            r.time,
          ]
        }}
        onSaved={past.reload}
      />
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
            past.reload()
          }}
        >
          This deletes the times that came from {undoing.fileName}. Other times stay.
        </Confirm>
      )}
    </>
  )
}

type Row = { line: number; swimmerName: string; status: 'OK' | 'DUPLICATE' | 'PROBLEM'; problem: string | null }

const statusNames: Record<Row['status'], string> = { OK: 'New', DUPLICATE: 'Already saved', PROBLEM: 'Problem' }

/** Checks a chosen file, shows what is in it, and saves the good rows once the coach agrees. */
function Upload<R extends Row>({
  path,
  noun,
  example,
  intro,
  hint,
  heads,
  cells,
  onSaved,
}: {
  path: string
  noun: string
  example: string
  intro: string
  hint: string
  heads: string[]
  cells: (row: R) => ReactNode[]
  onSaved?: () => void
}) {
  const [file, setFile] = useState<File>()
  const [rows, setRows] = useState<R[]>()
  const [error, setError] = useState('')
  const [saved, setSaved] = useState('')
  // A new key empties the file box, so the same file can be chosen again after a fix.
  const [inputKey, setInputKey] = useState(0)

  async function upload(to: string, chosen: File) {
    const body = new FormData()
    body.append('file', chosen)
    return (await api<{ rows: R[] }>('POST', to, body)).rows
  }

  async function check(chosen: File) {
    setRows(undefined)
    setSaved('')
    setError('')
    setFile(chosen)
    try {
      setRows(await upload(`${path}/check`, chosen))
    } catch (e) {
      setError(messageOf(e))
    } finally {
      setInputKey((k) => k + 1)
    }
  }

  const number = (status: Row['status'], from = rows) => from?.filter((r) => r.status === status).length ?? 0
  const fresh = number('OK')

  return (
    <>
      <section>
        <p>
          {intro} Nothing is saved until you've seen what's in it.{' '}
          <a href={example} download>
            Download an example file
          </a>
        </p>
        <Field label="CSV file" hint={hint}>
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
      {rows && file && (
        <section>
          <h2>{file.name}</h2>
          <p role="status">
            {count(fresh, `new ${noun}`)}, {number('DUPLICATE').toLocaleString()} already saved,{' '}
            {count(number('PROBLEM'), 'row')} with a problem
          </p>
          {fresh > 0 && (
            <Form
              submit={`Save ${count(fresh, noun)}`}
              onCancel={() => setRows(undefined)}
              action={async () => {
                const result = await upload(path, file)
                setRows(undefined)
                setSaved(`Saved ${count(number('OK', result), noun)} from ${file.name}.`)
                onSaved?.()
              }}
            >
              {number('PROBLEM') > 0 && (
                <p className="quiet">Rows with a problem are skipped. You can fix them and import the file again.</p>
              )}
            </Form>
          )}
          <Rows rows={rows} heads={heads} cells={cells} />
        </section>
      )}
    </>
  )
}

function Rows<R extends Row>({
  rows,
  heads,
  cells,
}: {
  rows: R[]
  heads: string[]
  cells: (row: R) => ReactNode[]
}) {
  // Problems come first, since they are what the coach needs to act on.
  const order = { PROBLEM: 0, OK: 1, DUPLICATE: 2 }
  const shown = rows.toSorted((a, b) => order[a.status] - order[b.status] || a.line - b.line).slice(0, 200)
  return (
    <div className="scroll">
      <table>
        <thead>
          <tr>
            <th>Row</th>
            <th>Status</th>
            {heads.map((head) => (
              <th key={head}>{head}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {shown.map((r) => (
            <tr key={r.line}>
              <td className="time">{r.line}</td>
              <td>
                <span className={r.status === 'PROBLEM' ? 'badge problem' : r.status === 'OK' ? 'badge' : 'quiet'}>
                  {statusNames[r.status]}
                </span>
              </td>
              {r.problem ? (
                <>
                  <td>{r.swimmerName}</td>
                  <td colSpan={heads.length - 1}>{r.problem}</td>
                </>
              ) : (
                cells(r).map((cell, i) => (
                  <td key={i} className="time">
                    {cell}
                  </td>
                ))
              )}
            </tr>
          ))}
        </tbody>
      </table>
      {rows.length > shown.length && (
        <p className="quiet">
          Showing the first {shown.length} of {rows.length.toLocaleString()} rows.
        </p>
      )}
    </div>
  )
}
