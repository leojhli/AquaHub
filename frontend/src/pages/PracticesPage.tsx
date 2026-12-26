import { useState } from 'react'
import { Link } from 'react-router'
import { api, type Group, type Practice, useLoad } from '../api'
import { addDays, formatClock, formatDay, formatWeekday, isoDay, mondayOf } from '../format'
import { Confirm, Dialog, Field, Form, Loaded, text } from '../ui'

export function PracticesPage({ coach }: { coach: boolean }) {
  const [monday, setMonday] = useState(() => mondayOf(new Date()))
  const from = isoDay(monday)
  const to = isoDay(addDays(monday, 6))
  const practices = useLoad<Practice[]>(`/practices?from=${from}&to=${to}`)
  const [editing, setEditing] = useState<Practice | 'new'>()
  const [deleting, setDeleting] = useState<Practice>()

  return (
    <>
      <div className="title">
        <h1>Practices</h1>
        {coach && (
          <button type="button" className="primary" onClick={() => setEditing('new')}>
            Plan practice
          </button>
        )}
      </div>
      <div className="week">
        <button type="button" onClick={() => setMonday(addDays(monday, -7))} aria-label="Week before">
          ←
        </button>
        <strong>
          {formatDay(from)} to {formatDay(to)}
        </strong>
        <button type="button" onClick={() => setMonday(addDays(monday, 7))} aria-label="Week after">
          →
        </button>
        <button type="button" onClick={() => setMonday(mondayOf(new Date()))}>
          This week
        </button>
      </div>
      <Loaded from={practices}>
        {(list) =>
          list.length === 0 ? (
            <section>
              <p>No practices planned this week.</p>
            </section>
          ) : (
            [...new Set(list.map((p) => p.practiceDate))].map((day) => (
              <section key={day}>
                <h2>{formatWeekday(day)}</h2>
                {list
                  .filter((p) => p.practiceDate === day)
                  .map((p) => (
                    <article key={p.id} className="practice">
                      <div className="when">
                        <strong className="time">{formatClock(p.startTime)}</strong>
                        <span className="quiet">{p.durationMinutes} min</span>
                      </div>
                      <div className="what">
                        <h3>{p.title}</h3>
                        <p className="quiet">
                          {p.groupName}
                          {p.location && `, ${p.location}`}
                        </p>
                        {p.plan && <p className="plan">{p.plan}</p>}
                      </div>
                      {coach && (
                        <div className="actions">
                          <button
                            type="button"
                            className="small"
                            aria-label={`Edit ${p.title}, ${p.groupName}`}
                            onClick={() => setEditing(p)}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="small"
                            aria-label={`Delete ${p.title}, ${p.groupName}`}
                            onClick={() => setDeleting(p)}
                          >
                            Delete
                          </button>
                        </div>
                      )}
                    </article>
                  ))}
              </section>
            ))
          )
        }
      </Loaded>
      {editing && (
        <PracticeDialog
          practice={editing === 'new' ? undefined : editing}
          onClose={() => setEditing(undefined)}
          onSaved={(saved) => {
            setMonday(mondayOf(new Date(`${saved.practiceDate}T00:00`)))
            practices.reload()
          }}
        />
      )}
      {deleting && (
        <Confirm
          title={`Delete ${deleting.title}?`}
          confirm="Delete practice"
          onClose={() => setDeleting(undefined)}
          action={async () => {
            await api('DELETE', `/practices/${deleting.id}`)
            setDeleting(undefined)
            practices.reload()
          }}
        >
          {deleting.groupName}, {formatWeekday(deleting.practiceDate)}. It can't be undone.
        </Confirm>
      )}
    </>
  )
}

function PracticeDialog({
  practice,
  onClose,
  onSaved,
}: {
  practice?: Practice
  onClose: () => void
  onSaved: (saved: Practice) => void
}) {
  const groups = useLoad<Group[]>('/groups')
  return (
    <Dialog title={practice ? 'Edit practice' : 'Plan practice'} onClose={onClose}>
      <Loaded from={groups}>
        {(list) =>
          list.length === 0 ? (
            <>
              <p>
                A practice belongs to a group. <Link to="/groups">Add a group first</Link>.
              </p>
              <button type="button" onClick={onClose}>
                Close
              </button>
            </>
          ) : (
            <Form
              submit={practice ? 'Save practice' : 'Plan practice'}
              onCancel={onClose}
              action={async (form) => {
                const input = {
                  groupId: Number(form.get('groupId')),
                  title: text(form, 'title'),
                  practiceDate: text(form, 'practiceDate'),
                  startTime: text(form, 'startTime'),
                  durationMinutes: Number(form.get('durationMinutes')),
                  location: text(form, 'location'),
                  plan: text(form, 'plan'),
                }
                const saved = await (practice
                  ? api<Practice>('PUT', `/practices/${practice.id}`, input)
                  : api<Practice>('POST', '/practices', input))
                onSaved(saved)
                onClose()
              }}
            >
              <Field label="Group">
                {(p) => (
                  <select {...p} name="groupId" defaultValue={practice?.groupId}>
                    {list.map((g) => (
                      <option key={g.id} value={g.id}>
                        {g.name}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
              <Field label="Title">
                {(p) => <input {...p} name="title" defaultValue={practice?.title} maxLength={120} required />}
              </Field>
              <div className="side-by-side">
                <Field label="Date">
                  {(p) => (
                    <input
                      {...p}
                      name="practiceDate"
                      type="date"
                      defaultValue={practice?.practiceDate ?? isoDay(new Date())}
                      required
                    />
                  )}
                </Field>
                <Field label="Start time">
                  {(p) => (
                    <input
                      {...p}
                      name="startTime"
                      type="time"
                      defaultValue={practice?.startTime.slice(0, 5) ?? '17:00'}
                      required
                    />
                  )}
                </Field>
                <Field label="Minutes">
                  {(p) => (
                    <input
                      {...p}
                      name="durationMinutes"
                      type="number"
                      min={1}
                      max={600}
                      defaultValue={practice?.durationMinutes ?? 60}
                      required
                    />
                  )}
                </Field>
              </div>
              <Field label="Location (optional)">
                {(p) => <input {...p} name="location" defaultValue={practice?.location} maxLength={120} />}
              </Field>
              <Field label="Plan (optional)">
                {(p) => <textarea {...p} name="plan" rows={6} defaultValue={practice?.plan} maxLength={5000} />}
              </Field>
            </Form>
          )
        }
      </Loaded>
    </Dialog>
  )
}
