import { Link } from 'react-router'
import { type Practice, type RecentBest, type SwimEvent, useLoad } from '../api'
import { addDays, count, courseNames, eventName, formatClock, formatDay, formatTime, formatWeekday, isoDay } from '../format'
import { Loaded } from '../ui'

// The server sends at most this many.
const mostBests = 20

export function HomePage() {
  const today = new Date()
  const practices = useLoad<Practice[]>(`/practices?from=${isoDay(today)}&to=${isoDay(addDays(today, 6))}`)
  const bests = useLoad<RecentBest[]>(`/recent-bests?since=${isoDay(addDays(today, -30))}`)
  const events = useLoad<SwimEvent[]>('/events')

  return (
    <>
      <h1>This week</h1>
      <div className="columns">
        <section>
          <h2>Next practices</h2>
          <Loaded from={practices}>
            {(list) =>
              list.length === 0 ? (
                <p className="quiet">
                  Nothing planned for the next 7 days. <Link to="/practices/new">Plan a practice</Link>
                </p>
              ) : (
                <ul className="rows">
                  {list.map((p) => (
                    <li key={p.id}>
                      <div>
                        <Link to={`/practices/${p.id}`}>{p.title}</Link>
                        <span className="quiet">
                          {p.groupName}, {formatWeekday(p.practiceDate)}
                        </span>
                      </div>
                      <span className="time">{formatClock(p.startTime)}</span>
                    </li>
                  ))}
                </ul>
              )
            }
          </Loaded>
        </section>
        <section>
          <h2>New personal bests</h2>
          <Loaded from={bests}>
            {(list) =>
              list.length === 0 ? (
                <p className="quiet">No personal bests in the last 30 days.</p>
              ) : (
                <>
                  <p className="quiet">{list.length === mostBests ? `The latest ${mostBests}` : count(list.length, 'best')} from the last 30 days</p>
                  <ul className="rows">
                    {list.map((b) => {
                      const event = events.data?.find((e) => e.id === b.eventId)
                      return (
                        <li key={b.id}>
                          <div>
                            <Link to={`/swimmers/${b.swimmerId}?event=${b.eventId}`}>{b.swimmerName}</Link>
                            <span className="quiet">
                              {event && `${eventName(event)}, ${courseNames[event.course]}, `}
                              {formatDay(b.swumOn)}
                            </span>
                          </div>
                          <div className="figures">
                            <strong className="time">{formatTime(b.timeCs)}</strong>
                            <span className="quiet time">{formatTime(b.previousBestCs - b.timeCs)} faster</span>
                          </div>
                        </li>
                      )
                    })}
                  </ul>
                </>
              )
            }
          </Loaded>
        </section>
      </div>
    </>
  )
}
