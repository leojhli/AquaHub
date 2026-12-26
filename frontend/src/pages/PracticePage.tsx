import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import {
  api,
  type Attendance,
  type PersonalBest,
  type Practice,
  type SwimEvent,
  type SwimmerBest,
  useLoad,
} from '../api'
import { courseNames, formatClock, formatWeekday, isoDay } from '../format'
import { blockDistance, describeLine, describePace, formatTarget, paceTable, timedSeconds, unitOf } from '../sets'
import { Confirm, Form, Loaded } from '../ui'

/** `swimmer` is who is looking, or undefined for a coach. */
export function PracticePage({ swimmer }: { swimmer?: { id: number; name: string } }) {
  const id = Number(useParams().id)
  const practice = useLoad<Practice>(`/practices/${id}`)
  const [deleting, setDeleting] = useState(false)
  const navigate = useNavigate()
  const coach = !swimmer

  return (
    <Loaded from={practice}>
      {(p) => (
        <>
          <div className="title">
            <div>
              <h1>{p.title}</h1>
              <p>
                {p.groupName}, {formatWeekday(p.practiceDate)}, {formatClock(p.startTime)}, {p.durationMinutes} min
                {p.location && `, ${p.location}`}
              </p>
            </div>
            <div className="actions no-print">
              {coach && (
                <Link className="button primary" to={`/practices/${id}/edit`}>
                  Edit
                </Link>
              )}
              <button type="button" onClick={() => window.print()}>
                Print
              </button>
              {coach && (
                <>
                  <Link className="button" to={`/practices/new?copy=${id}`}>
                    Copy
                  </Link>
                  <button type="button" onClick={() => setDeleting(true)}>
                    Delete
                  </button>
                </>
              )}
            </div>
          </div>
          {(p.sets.length > 0 || p.notes) && (
            <section>
              {p.sets.length > 0 && <Sets practice={p} />}
              {p.notes && (
                <div>
                  <h3>Notes</h3>
                  <p className="notes">{p.notes}</p>
                </div>
              )}
            </section>
          )}
          {p.sets.length === 0 && !p.notes && (
            <section>
              <p className="quiet">No sets written yet.</p>
            </section>
          )}
          <Paces practice={p} swimmer={swimmer} />
          {coach && <AttendanceSection practice={p} />}
          {deleting && (
            <Confirm
              title={`Delete ${p.title}?`}
              confirm="Delete practice"
              onClose={() => setDeleting(false)}
              action={async () => {
                await api('DELETE', `/practices/${id}`)
                navigate(`/practices?week=${p.practiceDate}`)
              }}
            >
              This also deletes its attendance. It can't be undone.
            </Confirm>
          )}
        </>
      )}
    </Loaded>
  )
}

function Sets({ practice }: { practice: Practice }) {
  const unit = unitOf(practice.course)
  const minutes = Math.round(timedSeconds(practice.sets) / 60)
  return (
    <>
      <h2>
        {practice.distance.toLocaleString()} {unit}{' '}
        <span className="quiet">
          {courseNames[practice.course]}
          {minutes > 0 && `, send-offs add up to ${minutes} min`}
        </span>
      </h2>
      {practice.sets.map((block, i) => (
        <div key={i} className="block">
          <h3>
            {block.name}
            {block.rounds > 1 && `, ${block.rounds} rounds`}{' '}
            <span className="quiet">
              {blockDistance(block).toLocaleString()} {unit}
            </span>
          </h3>
          <ul>
            {block.lines.map((line, j) => (
              <li key={j}>
                <strong>{describeLine(line)}</strong>
                {[describePace(line), line.note].filter(Boolean).map((detail) => (
                  <span key={detail} className="quiet">
                    {detail}
                  </span>
                ))}
              </li>
            ))}
          </ul>
        </div>
      ))}
    </>
  )
}

function Paces({ practice, swimmer }: { practice: Practice; swimmer?: { id: number; name: string } }) {
  const lines = practice.sets.flatMap((b) => b.lines).filter((l) => l.paceDistance !== null)
  const needed = lines.length > 0
  const events = useLoad<SwimEvent[]>(needed ? '/events' : null)
  const groupBests = useLoad<SwimmerBest[]>(
    needed && !swimmer ? `/groups/${practice.groupId}/bests?course=${practice.course}` : null,
  )
  const ownBests = useLoad<PersonalBest[]>(needed && swimmer ? `/swimmers/${swimmer.id}/bests` : null)
  if (!needed) return null

  const bests =
    groupBests.data ??
    ownBests.data?.map((b) => ({ ...b, swimmerId: swimmer!.id, swimmerName: swimmer!.name, birthYear: 0 }))
  const rows =
    bests && events.data && paceTable(lines, practice.course, events.data, bests).filter((r) => r.targets.some((t) => t !== null))

  return (
    <section>
      <h2>Times to hold</h2>
      <Loaded from={{ data: rows, error: events.error ?? groupBests.error ?? ownBests.error }}>
        {(shown) =>
          shown.length === 0 ? (
            <p className="quiet">
              These come from personal bests in a {courseNames[practice.course]}, and there are none yet for these races.
            </p>
          ) : (
            <div className="scroll">
              <table>
                <thead>
                  <tr>
                    <th>Swimmer</th>
                    {lines.map((line, i) => (
                      <th key={i}>
                        {describeLine({ ...line, sendOffSeconds: null })}
                        <br />
                        {describePace(line)}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {shown.map((row) => (
                    <tr key={row.swimmerId}>
                      <td>{row.swimmerName}</td>
                      {row.targets.map((t, i) => (
                        <td key={i} className="time">
                          {t === null ? <span className="quiet">No best</span> : formatTarget(t)}
                        </td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        }
      </Loaded>
    </section>
  )
}

function AttendanceSection({ practice }: { practice: Practice }) {
  const attendance = useLoad<Attendance[]>(`/practices/${practice.id}/attendance`)
  if (practice.practiceDate > isoDay(new Date())) return null
  return (
    <section className="no-print">
      <h2>Attendance</h2>
      <Loaded from={attendance}>
        {(list) =>
          list.length === 0 ? (
            <p className="quiet">There are no swimmers in this group.</p>
          ) : (
            <AttendanceForm practiceId={practice.id} initial={list} />
          )
        }
      </Loaded>
    </section>
  )
}

function AttendanceForm({ practiceId, initial }: { practiceId: number; initial: Attendance[] }) {
  const [saved, setSaved] = useState(initial)
  // Before attendance is taken everyone is ticked, since unticking the few who are away is quicker.
  const [present, setPresent] = useState(
    () => new Set(initial.filter((a) => a.present !== false).map((a) => a.swimmerId)),
  )
  const taken = saved.some((a) => a.present !== null)
  const changed = saved.some((a) => a.present !== present.has(a.swimmerId))

  return (
    <Form
      submit="Save attendance"
      action={async () => {
        setSaved(await api<Attendance[]>('PUT', `/practices/${practiceId}/attendance`, { presentIds: [...present] }))
      }}
    >
      <p className="quiet" role="status">
        {!taken
          ? 'Not taken yet. Untick anyone who is away, then save.'
          : changed
            ? 'You have changes to save.'
            : `Saved. ${present.size} of ${saved.length} came.`}
      </p>
      <div className="ticks">
        {saved.map((a) => (
          <label key={a.swimmerId}>
            <input
              type="checkbox"
              checked={present.has(a.swimmerId)}
              onChange={(e) => {
                const next = new Set(present)
                if (e.target.checked) next.add(a.swimmerId)
                else next.delete(a.swimmerId)
                setPresent(next)
              }}
            />
            {a.swimmerName}
          </label>
        ))}
      </div>
    </Form>
  )
}
