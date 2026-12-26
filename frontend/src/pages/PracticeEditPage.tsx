import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { api, type Course, type Group, type Practice, type SwimEvent, useLoad } from '../api'
import { addDays, courseNames, isoDay, parseDay } from '../format'
import { ErrorNote, Field, Form, text } from '../ui'
import { type DraftBlock, draftOf, fitPaces, newBlock, readDraft, SetBuilder } from '../SetBuilder'

/** Plans a new practice, optionally from a copy of another, or changes an existing one. */
export function PracticeEditPage() {
  const { id } = useParams()
  const [params] = useSearchParams()
  const source = id ?? params.get('copy')
  const practice = useLoad<Practice>(source ? `/practices/${Number(source)}` : null)
  const groups = useLoad<Group[]>('/groups')
  const events = useLoad<SwimEvent[]>('/events')
  const error = practice.error ?? groups.error ?? events.error

  if (error) return <ErrorNote>{error}</ErrorNote>
  if ((source && !practice.data) || !groups.data || !events.data) return <p className="quiet">Loading…</p>
  if (groups.data.length === 0)
    return (
      <>
        <h1>Plan practice</h1>
        <section>
          <p>
            A practice belongs to a group. <Link to="/groups">Add a group first</Link>.
          </p>
        </section>
      </>
    )

  const start = practice.data
  return (
    <Editor
      key={source ?? 'new'}
      id={id ? Number(id) : undefined}
      groups={groups.data}
      events={events.data}
      // A copy starts a week later, because most practices repeat weekly.
      start={start && !id ? { ...start, practiceDate: isoDay(addDays(parseDay(start.practiceDate), 7)) } : start}
    />
  )
}

function Editor({
  id,
  start,
  groups,
  events,
}: {
  id?: number
  start?: Practice
  groups: Group[]
  events: SwimEvent[]
}) {
  const navigate = useNavigate()
  const [course, setCourse] = useState<Course>(start?.course ?? 'SCM')
  const [blocks, setBlocks] = useState<DraftBlock[]>(() =>
    start ? draftOf(start.sets) : [newBlock('Warm-up'), newBlock('Main set'), newBlock('Cool-down')],
  )
  const unsaved = useRef(false)
  const changed = () => {
    unsaved.current = true
  }

  useEffect(() => {
    const warn = (e: BeforeUnloadEvent) => {
      if (unsaved.current) e.preventDefault()
    }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [])

  return (
    <>
      <h1>{id ? 'Edit practice' : 'Plan practice'}</h1>
      <div onChange={changed} onClick={changed}>
        <Form
          submit="Save practice"
          onCancel={() => navigate(id ? `/practices/${id}` : '/practices')}
          action={async (form) => {
            const input = {
              groupId: Number(form.get('groupId')),
              title: text(form, 'title'),
              practiceDate: text(form, 'practiceDate'),
              startTime: text(form, 'startTime'),
              durationMinutes: Number(form.get('durationMinutes')),
              location: text(form, 'location'),
              notes: text(form, 'notes'),
              course,
              sets: readDraft(blocks),
            }
            const saved = await (id
              ? api<Practice>('PUT', `/practices/${id}`, input)
              : api<Practice>('POST', '/practices', input))
            unsaved.current = false
            navigate(`/practices/${saved.id}`)
          }}
        >
          <section>
            <div className="side-by-side wide">
              <Field label="Title">
                {(p) => <input {...p} name="title" defaultValue={start?.title} maxLength={120} required />}
              </Field>
              <Field label="Group">
                {(p) => (
                  <select {...p} name="groupId" defaultValue={start?.groupId}>
                    {groups.map((g) => (
                      <option key={g.id} value={g.id}>
                        {g.name}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
            </div>
            <div className="side-by-side">
              <Field label="Date">
                {(p) => (
                  <input
                    {...p}
                    name="practiceDate"
                    type="date"
                    defaultValue={start?.practiceDate ?? isoDay(new Date())}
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
                    defaultValue={start?.startTime.slice(0, 5) ?? '17:00'}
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
                    defaultValue={start?.durationMinutes ?? 60}
                    required
                  />
                )}
              </Field>
              <Field label="Pool">
                {(p) => (
                  <select
                    {...p}
                    value={course}
                    onChange={(e) => {
                      const chosen = e.target.value as Course
                      setCourse(chosen)
                      setBlocks(fitPaces(blocks, events, chosen))
                    }}>
                    {Object.entries(courseNames).map(([value, name]) => (
                      <option key={value} value={value}>
                        {name}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
              <Field label="Location (optional)">
                {(p) => <input {...p} name="location" defaultValue={start?.location} maxLength={120} />}
              </Field>
            </div>
          </section>
          <SetBuilder blocks={blocks} onChange={setBlocks} course={course} events={events} />
          <section>
            <Field label="Notes (optional)">
              {(p) => <textarea {...p} name="notes" rows={3} defaultValue={start?.notes} maxLength={5000} />}
            </Field>
          </section>
        </Form>
      </div>
    </>
  )
}
