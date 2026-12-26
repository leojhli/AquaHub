import { Link, useSearchParams } from 'react-router'
import { type Course, type Group, type SwimEvent, type Swimmer, type SwimmerBest, useLoad } from '../api'
import { courseNames, eventName, formatDay, formatTime } from '../format'
import { Field, Loaded } from '../ui'

/** The club's fastest swimmers in an event, for choosing relays and entries. */
export function RankingsPage() {
  const events = useLoad<SwimEvent[]>('/events')
  const groups = useLoad<Group[]>('/groups')
  const swimmers = useLoad<Swimmer[]>('/swimmers')
  const [params, setParams] = useSearchParams()

  const event =
    events.data?.find((e) => String(e.id) === params.get('event')) ??
    events.data?.find((e) => e.distance === 100 && e.stroke === 'FREE')
  const group = params.get('group') ?? ''
  const oldest = Number(params.get('age')) || null
  const ranking = useLoad<SwimmerBest[]>(event ? `/rankings?eventId=${event.id}` : null)

  function choose(changes: Record<string, string>) {
    const next = { event: String(event?.id), group, age: params.get('age') ?? '', ...changes }
    setParams(Object.fromEntries(Object.entries(next).filter(([, value]) => value)), { replace: true })
  }

  const thisYear = new Date().getFullYear()
  const groupOf = new Map(swimmers.data?.map((s) => [s.id, s]))
  const shown = ranking.data?.filter(
    (r) =>
      (!group || String(groupOf.get(r.swimmerId)?.groupId) === group) && (!oldest || thisYear - r.birthYear <= oldest),
  )

  return (
    <>
      <h1>Rankings</h1>
      <div className="filters">
        <Field label="Pool">
          {(p) => (
            <select
              {...p}
              value={event?.course}
              onChange={(e) => {
                const course = e.target.value as Course
                const same = events.data?.find(
                  (x) => x.course === course && x.stroke === event?.stroke && x.distance === event.distance,
                )
                choose({ event: String((same ?? events.data?.find((x) => x.course === course))?.id) })
              }}
            >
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
            <select {...p} value={event?.id} onChange={(e) => choose({ event: e.target.value })}>
              {events.data
                ?.filter((e) => e.course === event?.course)
                .map((e) => (
                  <option key={e.id} value={e.id}>
                    {eventName(e)}
                  </option>
                ))}
            </select>
          )}
        </Field>
        <Field label="Group">
          {(p) => (
            <select {...p} value={group} onChange={(e) => choose({ group: e.target.value })}>
              <option value="">All groups</option>
              {groups.data?.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.name}
                </option>
              ))}
            </select>
          )}
        </Field>
        <Field label="Age on December 31">
          {(p) => (
            <select {...p} value={oldest ?? ''} onChange={(e) => choose({ age: e.target.value })}>
              <option value="">Any age</option>
              {[10, 12, 14, 16, 18].map((age) => (
                <option key={age} value={age}>
                  {age} and under
                </option>
              ))}
            </select>
          )}
        </Field>
      </div>
      <Loaded from={{ data: shown, error: ranking.error ?? events.error }}>
        {(list) =>
          list.length === 0 ? (
            <section>
              <p>Nobody has a time in this event yet.</p>
            </section>
          ) : (
            <section className="scroll">
              <table>
                <thead>
                  <tr>
                    <th>Rank</th>
                    <th>Swimmer</th>
                    <th>Best</th>
                    <th>Swum</th>
                    <th>Group</th>
                    <th>Birth year</th>
                  </tr>
                </thead>
                <tbody>
                  {list.map((r) => (
                    <tr key={r.swimmerId}>
                      {/* Equal times share a rank. */}
                      <td className="time">{list.findIndex((x) => x.timeCs === r.timeCs) + 1}</td>
                      <td>
                        <Link to={`/swimmers/${r.swimmerId}?event=${r.eventId}`}>{r.swimmerName}</Link>
                      </td>
                      <td className="time">
                        <strong>{formatTime(r.timeCs)}</strong>
                      </td>
                      <td>{formatDay(r.swumOn)}</td>
                      <td>{groupOf.get(r.swimmerId)?.groupName ?? 'None'}</td>
                      <td className="time">{r.birthYear}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>
          )
        }
      </Loaded>
    </>
  )
}
