import { useRef, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { api, type AttendanceCount, type Course, type IssuedLogin, type PersonalBest, type SwimEvent, type Swimmer, type SwimTime, useLoad } from '../api'
import { addDays, count, courseNames, eventName, formatDay, formatTime, isoDay } from '../format'
import { IssuedLoginNote } from '../IssuedLoginNote'
import { ProgressChart } from '../ProgressChart'
import { Confirm, Dialog, Field, Form, Loaded, text } from '../ui'
import { SwimmerDialog } from './SwimmersPage'

type Open = 'time' | 'edit' | 'login' | 'delete'

/** One swimmer's bests and progress. Coaches can also change things here. */
export function SwimmerPage({ id, coach }: { id: number; coach: boolean }) {
  const swimmer = useLoad<Swimmer>(`/swimmers/${id}`)
  const bests = useLoad<PersonalBest[]>(`/swimmers/${id}/bests`)
  const times = useLoad<SwimTime[]>(`/swimmers/${id}/times`)
  const events = useLoad<SwimEvent[]>('/events')
  const attendance = useLoad<AttendanceCount>(`/swimmers/${id}/attendance?since=${isoDay(addDays(new Date(), -90))}`)
  const [params, setParams] = useSearchParams()
  const [open, setOpen] = useState<Open>()
  const [deletingTime, setDeletingTime] = useState<SwimTime>()
  const navigate = useNavigate()
  const progress = useRef<HTMLElement>(null)

  const close = () => setOpen(undefined)
  const reloadTimes = () => {
    bests.reload()
    times.reload()
  }

  // Events in the usual meet order, which is how the server lists them.
  const swum = events.data?.filter((e) => bests.data?.some((b) => b.eventId === e.id)) ?? []
  const selected = swum.find((e) => String(e.id) === params.get('event')) ?? swum[0]
  const swims = times.data?.filter((t) => t.eventId === selected?.id) ?? []

  return (
    <Loaded from={swimmer}>
      {(s) => (
        <>
          <div className="title">
            <div>
              <h1>
                {s.firstName} {s.lastName}
              </h1>
              <p className="quiet">
                {s.leftOn ? `Left the club ${formatDay(s.leftOn)}` : (s.groupName ?? 'No group')}, born {s.birthYear}
              </p>
              {attendance.data && attendance.data.marked > 0 && (
                <p className="quiet">
                  Came to {attendance.data.present} of {count(attendance.data.marked, 'practice')} in the last 90 days
                </p>
              )}
              {coach && !s.consentOn && !s.leftOn && <p className="badge problem">No consent recorded</p>}
            </div>
            <div className="actions">
              {coach && (
                <>
                  <button type="button" className="primary" onClick={() => setOpen('time')}>
                    Add time
                  </button>
                  <button type="button" onClick={() => setOpen('edit')}>
                    Edit
                  </button>
                  {!s.leftOn && (
                    <button type="button" onClick={() => setOpen('login')}>
                      {s.username ? 'Reset password' : 'Create login'}
                    </button>
                  )}
                </>
              )}
              <a className="button" href={`/api/swimmers/${id}/data`} download>
                Download data
              </a>
              {coach && (
                <button type="button" onClick={() => setOpen('delete')}>
                  Delete
                </button>
              )}
            </div>
          </div>

          <Loaded from={{ data: bests.data && events.data && times.data, error: bests.error ?? events.error ?? times.error }}>
            {() =>
              !selected ? (
                <section>
                  <p>No times yet.{coach && ' Add one, or import a results file.'}</p>
                </section>
              ) : (
                <div className="columns swimmer">
                  <section>
                    <h2>Personal bests</h2>
                    <Bests
                      events={swum}
                      bests={bests.data!}
                      selectedId={selected.id}
                      onSelect={(e) => {
                        setParams({ event: String(e.id) }, { replace: true })
                        // On a phone the chart is below the list, out of sight.
                        if (window.innerWidth < 896) progress.current?.scrollIntoView()
                      }}
                    />
                  </section>
                  <section ref={progress}>
                    <h2>
                      {eventName(selected)} <span className="quiet">{courseNames[selected.course]}</span>
                    </h2>
                    {swims.length > 1 ? (
                      <ProgressChart swims={swims} label={`${eventName(selected)} times by date`} />
                    ) : (
                      <p className="quiet">The progress chart appears after a second swim.</p>
                    )}
                    <Swims swims={swims} onDelete={coach ? setDeletingTime : undefined} />
                  </section>
                </div>
              )
            }
          </Loaded>

          {open === 'time' && events.data && (
            <TimeDialog
              swimmerId={id}
              events={events.data}
              initial={selected}
              onClose={close}
              onSaved={(eventId) => {
                reloadTimes()
                setParams({ event: String(eventId) }, { replace: true })
              }}
            />
          )}
          {open === 'edit' && <SwimmerDialog swimmer={s} onClose={close} onSaved={swimmer.reload} />}
          {open === 'login' && <LoginDialog swimmer={s} onClose={close} onIssued={swimmer.reload} />}
          {open === 'delete' && (
            <Confirm
              title={`Delete ${s.firstName} ${s.lastName}?`}
              confirm="Delete swimmer"
              onClose={close}
              action={async () => {
                await api('DELETE', `/swimmers/${id}`)
                navigate('/swimmers')
              }}
            >
              This also deletes {count(times.data?.length ?? 0, 'recorded time')}, their attendance and their login. It can't be undone.
            </Confirm>
          )}
          {deletingTime && (
            <Confirm
              title="Delete this time?"
              confirm="Delete time"
              onClose={() => setDeletingTime(undefined)}
              action={async () => {
                await api('DELETE', `/swimmers/${id}/times/${deletingTime.id}`)
                setDeletingTime(undefined)
                reloadTimes()
              }}
            >
              {formatTime(deletingTime.timeCs)} on {formatDay(deletingTime.swumOn)}. It can't be undone.
            </Confirm>
          )}
        </>
      )}
    </Loaded>
  )
}

function Bests({
  events,
  bests,
  selectedId,
  onSelect,
}: {
  events: SwimEvent[]
  bests: PersonalBest[]
  selectedId: number
  onSelect: (event: SwimEvent) => void
}) {
  const courses = [...new Set(events.map((e) => e.course))]
  return courses.map((course: Course) => (
    <div key={course}>
      <h3>{courseNames[course]}</h3>
      <ul className="bests">
        {events
          .filter((e) => e.course === course)
          .map((e) => {
            const best = bests.find((b) => b.eventId === e.id)!
            const dropped = best.firstCs - best.timeCs
            return (
              <li key={e.id}>
                <button type="button" aria-pressed={e.id === selectedId} onClick={() => onSelect(e)}>
                  <span>{eventName(e)}</span>
                  <strong className="time">{formatTime(best.timeCs)}</strong>
                  <span className="quiet">{formatDay(best.swumOn)}</span>
                  <span className="quiet time">
                    {dropped > 0 ? `${formatTime(dropped)} faster than first` : count(best.swims, 'swim')}
                  </span>
                </button>
              </li>
            )
          })}
      </ul>
    </div>
  ))
}

function Swims({ swims, onDelete }: { swims: SwimTime[]; onDelete?: (swim: SwimTime) => void }) {
  return (
    <div className="scroll">
      <table>
        <thead>
          <tr>
            <th>Date</th>
            <th>Time</th>
            <th>Against best then</th>
            <th>Meet</th>
            {onDelete && <th><span className="hidden">Delete</span></th>}
          </tr>
        </thead>
        <tbody>
          {swims.map((t) => (
            <tr key={t.id}>
              <td>{formatDay(t.swumOn)}</td>
              <td className="time">
                <strong>{formatTime(t.timeCs)}</strong>
              </td>
              <td>
                <Difference swim={t} />
              </td>
              <td>{t.meet}</td>
              {onDelete && (
                <td>
                  <button
                    type="button"
                    className="small"
                    aria-label={`Delete ${formatTime(t.timeCs)} on ${formatDay(t.swumOn)}`}
                    onClick={() => onDelete(t)}
                  >
                    Delete
                  </button>
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function Difference({ swim }: { swim: SwimTime }) {
  if (swim.previousBestCs === null) return <span className="quiet">First swim</span>
  const difference = swim.timeCs - swim.previousBestCs
  if (difference < 0)
    return (
      <span className="badge">
        <span className="time">−{formatTime(-difference)}</span> New best
      </span>
    )
  return <span className="quiet time">{difference === 0 ? 'Equal' : `+${formatTime(difference)}`}</span>
}

function TimeDialog({
  swimmerId,
  events,
  initial,
  onClose,
  onSaved,
}: {
  swimmerId: number
  events: SwimEvent[]
  initial?: SwimEvent
  onClose: () => void
  onSaved: (eventId: number) => void
}) {
  const [course, setCourse] = useState<Course>(initial?.course ?? 'SCM')
  const today = isoDay(new Date())
  return (
    <Dialog title="Add time" onClose={onClose}>
      <Form
        submit="Add time"
        onCancel={onClose}
        action={async (form) => {
          const eventId = Number(form.get('eventId'))
          await api('POST', `/swimmers/${swimmerId}/times`, {
            eventId,
            time: text(form, 'time'),
            swumOn: text(form, 'swumOn'),
            meet: text(form, 'meet'),
          })
          onSaved(eventId)
          onClose()
        }}
      >
        <Field label="Pool">
          {(p) => (
            <select {...p} value={course} onChange={(e) => setCourse(e.target.value as Course)}>
              {Object.entries(courseNames).map(([value, name]) => (
                <option key={value} value={value}>
                  {name}
                </option>
              ))}
            </select>
          )}
        </Field>
        <Field label="Event">
          {(p) => (
            <select {...p} key={course} name="eventId" defaultValue={initial?.course === course ? initial.id : undefined}>
              {events
                .filter((e) => e.course === course)
                .map((e) => (
                  <option key={e.id} value={e.id}>
                    {eventName(e)}
                  </option>
                ))}
            </select>
          )}
        </Field>
        <Field label="Time" hint="Like 28.31 or 1:02.45">
          {(p) => <input {...p} name="time" autoComplete="off" required />}
        </Field>
        <Field label="Date swum">
          {(p) => <input {...p} name="swumOn" type="date" max={today} defaultValue={today} required />}
        </Field>
        <Field label="Meet (optional)">{(p) => <input {...p} name="meet" maxLength={120} />}</Field>
      </Form>
    </Dialog>
  )
}

function LoginDialog({
  swimmer,
  onClose,
  onIssued,
}: {
  swimmer: Swimmer
  onClose: () => void
  onIssued: () => void
}) {
  const [issued, setIssued] = useState<IssuedLogin>()
  // Kept from when the dialog opened, because issuing a login changes swimmer.username.
  const [existing] = useState(swimmer.username)
  const issue = async (username: string) => {
    setIssued(await api('POST', `/swimmers/${swimmer.id}/login`, { username }))
    onIssued()
  }

  return (
    <Dialog title={existing ? 'Reset password' : 'Create login'} onClose={onClose}>
      {issued ? (
        <IssuedLoginNote login={issued} name={swimmer.firstName} onDone={onClose} />
      ) : existing ? (
        <Form submit="Reset password" onCancel={onClose} action={() => issue(existing)}>
          <p>
            {swimmer.firstName}'s old password stops working and they are signed out. You'll get a temporary one to give
            them.
          </p>
        </Form>
      ) : !swimmer.consentOn ? (
        <>
          <p>
            First record who agreed to {swimmer.firstName}'s data being kept, and when. Do that under Edit. For anyone
            under 18, ask a parent or guardian.
          </p>
          <div className="actions">
            <button type="button" onClick={onClose}>
              Close
            </button>
          </div>
        </>
      ) : (
        <Form submit="Create login" onCancel={onClose} action={(form) => issue(text(form, 'username'))}>
          <Field label="Username" hint="3 to 40 letters, numbers, dots, dashes or underscores.">
            {(p) => (
              <input
                {...p}
                name="username"
                defaultValue={`${swimmer.firstName}.${swimmer.lastName}`.toLowerCase().replace(/[^a-z0-9._-]/g, '')}
                autoComplete="off"
                autoCapitalize="none"
                required
              />
            )}
          </Field>
        </Form>
      )}
    </Dialog>
  )
}
