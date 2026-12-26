import { api, type Me } from '../api'
import { Field, Form, text } from '../ui'

export function SignInPage({ onSignedIn }: { onSignedIn: (me: Me) => void }) {
  return (
    <main className="narrow">
      <img src="/icon.svg" alt="" width="48" height="48" />
      <h1>Swim Club Tracker</h1>
      <section>
        <Form
          submit="Sign in"
          action={async (form) =>
            onSignedIn(
              await api<Me>('POST', '/auth/login', {
                username: text(form, 'username'),
                password: String(form.get('password')),
              }),
            )
          }
        >
          <Field label="Username">
            {(p) => <input {...p} name="username" autoComplete="username" autoCapitalize="none" required />}
          </Field>
          <Field label="Password">
            {(p) => <input {...p} name="password" type="password" autoComplete="current-password" required />}
          </Field>
        </Form>
      </section>
      <p className="quiet">Swimmers: your coach gives you your username and first password.</p>
    </main>
  )
}
