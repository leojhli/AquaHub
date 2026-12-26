import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, type Practice, useLoad } from '../api'
import { addDays, count, formatClock, formatDay, formatWeekday, isoDay, mondayOf, parseDay } from '../format'
import { unitOf } from '../sets'
import { Dialog, Form, Loaded } from '../ui'

export function PracticesPage({ coach }: { coach: boolean }) {
  const [params, setParams] = useSearchParams()
  const week = params.get('week')
  const monday = mondayOf(week && /^\d{4}-\d\d-\d\d$/.test(week) ? parseDay(week) : new Date())
  const from = isoDay(monday)
  const to = isoDay(addDays(monday, 6))
  const next = isoDay(addDays(monday, 7))
  const practices = useLoad<Practice[]>(`/practices?from=${from}&to=${to}`)
  const [copying, setCopying] = useState(false)
  const show = (day: string) => setParams({ week: day }, { replace: true })

  return (
    <>
      <div className="title">
        <h1>Practices</h1>
        {coach && (
          <div className="actions">
            <Link className="button primary" to="/practices/new">
              Plan practice
            </Link>
            <button type="button" onClick={() => setCopying(true)} disabled={!practices.data?.length}>
              Copy to next week
            </button>
          </div>
        )}
      </div>
      <div className="week">
        <button type="button" onClick={() => show(isoDay(addDays(monday, -7)))} aria-label="Week before">
          ←
        </button>
        <strong>
          {formatDay(from)} to {formatDay(to)}
        </strong>
        <button type="button" onClick={() => show(next)} aria-label="Week after">
          →
        </button>
        <button type="button" onClick={() => setParams({}, { replace: true })}>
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
                <ul className="rows">
                  {list
                    .filter((p) => p.practiceDate === day)
                    .map((p) => (
                      <li key={p.id} className="practice">
                        <span className="when">
                          <strong className="time">{formatClock(p.startTime)}</strong>
                          <span className="quiet">{p.durationMinutes} min</span>
                        </span>
                        <div>
                          <Link to={`/practices/${p.id}`}>{p.title}</Link>
                          <span className="quiet">
                            {p.groupName}
                            {p.location && `, ${p.location}`}
                          </span>
                        </div>
                        {p.distance > 0 && (
                          <span className="time">
                            {p.distance.toLocaleString()} {unitOf(p.course)}
                          </span>
                        )}
                      </li>
                    ))}
                </ul>
              </section>
            ))
          )
        }
      </Loaded>
      {copying && (
        <Dialog title="Copy to next week?" onClose={() => setCopying(false)}>
          <p>
            Copies {count(practices.data?.length ?? 0, 'practice')} with their sets to the week of {formatDay(next)}. A
            group that already has a practice at the same day and time keeps it.
          </p>
          <Form
            submit="Copy practices"
            onCancel={() => setCopying(false)}
            action={async () => {
              await api('POST', '/practices/copy-week', { from, to: next })
              setCopying(false)
              show(next)
            }}
          />
        </Dialog>
      )}
    </>
  )
}
