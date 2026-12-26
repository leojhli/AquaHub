import { useState } from 'react'
import { api, type Me } from '../api'
import { Field, Form } from '../ui'

/** `first` is for someone who has just signed in with a temporary password. */
export function PasswordPage({ first = false, onChanged }: { first?: boolean; onChanged: (me: Me) => void }) {
  const [done, setDone] = useState(false)
  const content = (
    <>
      <h1>{first ? 'Choose your password' : 'Change password'}</h1>
      {done ? (
        <p role="status">Password changed. Your other devices have been signed out.</p>
      ) : (
        <section>
          <Form
            submit="Save password"
            action={async (form) => {
              const me = await api<Me>('POST', '/auth/password', {
                currentPassword: String(form.get('current')),
                newPassword: String(form.get('new')),
              })
              setDone(true)
              onChanged(me)
            }}
          >
            <Field label={first ? 'Password from your coach' : 'Current password'}>
              {(p) => <input {...p} name="current" type="password" autoComplete="current-password" required />}
            </Field>
            <Field label="New password" hint="At least 10 characters.">
              {(p) => (
                <input {...p} name="new" type="password" autoComplete="new-password" minLength={10} maxLength={64} required />
              )}
            </Field>
          </Form>
        </section>
      )}
    </>
  )
  return first ? <main className="narrow">{content}</main> : <div className="narrow">{content}</div>
}
