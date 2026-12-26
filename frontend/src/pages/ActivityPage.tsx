import { Link } from 'react-router'
import { type ActivityEntry, useLoad } from '../api'
import { Loaded } from '../ui'

export function ActivityPage() {
  const entries = useLoad<ActivityEntry[]>('/activity')
  return (
    <>
      <h1>Activity log</h1>
      <p className="quiet">
        What coaches viewed and changed about swimmers and logins. It shows the latest 300 entries, and entries are
        deleted after a year.
      </p>
      <Loaded from={entries}>
        {(list) =>
          list.length === 0 ? (
            <p>Nothing yet.</p>
          ) : (
            <section className="scroll">
              <table>
                <thead>
                  <tr>
                    <th>When</th>
                    <th>Coach</th>
                    <th>What</th>
                    <th>Swimmer</th>
                  </tr>
                </thead>
                <tbody>
                  {list.map((e) => (
                    <tr key={e.id}>
                      <td className="time">{new Date(e.at).toLocaleString()}</td>
                      <td>{e.coach}</td>
                      <td>{e.action}</td>
                      <td>
                        {e.swimmerName ? (
                          <Link to={`/swimmers/${e.swimmerId}`}>{e.swimmerName}</Link>
                        ) : (
                          e.swimmerId !== null && <span className="quiet">Deleted</span>
                        )}
                      </td>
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
