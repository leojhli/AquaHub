import { useState } from 'react'
import { Link } from 'react-router'
import { api, type Coach, type IssuedLogin, useLoad } from '../api'
import { IssuedLoginNote } from '../IssuedLoginNote'
import { Confirm, Dialog, Field, Form, Loaded, text } from '../ui'

export function CoachesPage() {
  const coaches = useLoad<Coach[]>('/coaches')
  const [adding, setAdding] = useState(false)
  const [resetting, setResetting] = useState<Coach>()
  const [removing, setRemoving] = useState<Coach>()
  const [issued, setIssued] = useState<{ login: IssuedLogin; name: string }>()

  function close() {
    setAdding(false)
    setResetting(undefined)
    setIssued(undefined)
  }

  return (
    <>
      <div className="title">
        <h1>Coaches</h1>
        <div className="actions">
          <button type="button" className="primary" onClick={() => setAdding(true)}>
            Add coach
          </button>
          <Link className="button" to="/activity">
            Activity log
          </Link>
        </div>
      </div>
      <section>
        <p className="quiet">Every coach can see and change everything in the club.</p>
        <Loaded from={coaches}>
          {(list) => (
            <ul className="rows">
              {list.map((c) => (
                <li key={c.id}>
                  <div>
                    <strong>{c.displayName}</strong>
                    <span className="quiet">{c.username}</span>
                  </div>
                  {c.you ? (
                    <span className="quiet">You</span>
                  ) : (
                    <div className="actions">
                      <button type="button" aria-label={`Reset ${c.displayName}'s password`} onClick={() => setResetting(c)}>
                        Reset password
                      </button>
                      <button type="button" aria-label={`Remove ${c.displayName}`} onClick={() => setRemoving(c)}>
                        Remove
                      </button>
                    </div>
                  )}
                </li>
              ))}
            </ul>
          )}
        </Loaded>
      </section>

      {adding && (
        <Dialog title="Add coach" onClose={close}>
          {issued ? (
            <IssuedLoginNote {...issued} onDone={close} />
          ) : (
            <Form
              submit="Add coach"
              onCancel={close}
              action={async (form) => {
                const input = { displayName: text(form, 'displayName'), username: text(form, 'username') }
                setIssued({ login: await api('POST', '/coaches', input), name: input.displayName })
                coaches.reload()
              }}
            >
              <Field label="Name">{(p) => <input {...p} name="displayName" maxLength={80} required />}</Field>
              <Field label="Username" hint="3 to 40 letters, numbers, dots, dashes or underscores.">
                {(p) => <input {...p} name="username" autoComplete="off" autoCapitalize="none" required />}
              </Field>
            </Form>
          )}
        </Dialog>
      )}
      {resetting && (
        <Dialog title={`Reset ${resetting.displayName}'s password`} onClose={close}>
          {issued ? (
            <IssuedLoginNote {...issued} onDone={close} />
          ) : (
            <Form
              submit="Reset password"
              onCancel={close}
              action={async () =>
                setIssued({
                  login: await api('POST', `/coaches/${resetting.id}/password`),
                  name: resetting.displayName,
                })
              }
            >
              <p>Their old password stops working and they are signed out. You'll get a temporary one to give them.</p>
            </Form>
          )}
        </Dialog>
      )}
      {removing && (
        <Confirm
          title={`Remove ${removing.displayName}?`}
          confirm="Remove coach"
          onClose={() => setRemoving(undefined)}
          action={async () => {
            await api('DELETE', `/coaches/${removing.id}`)
            setRemoving(undefined)
            coaches.reload()
          }}
        >
          They are signed out and can't sign in again. Everything they entered stays.
        </Confirm>
      )}
    </>
  )
}
