import { Link } from 'react-router'
import { api, type Me, useLoad } from '../api'
import { Field, Form, text } from '../ui'

export function SignInPage({ onSignedIn }: { onSignedIn: (me: Me) => void }) {
  const demo = useLoad<{ demo: boolean }>('/demo').data?.demo
  const signIn = async (username: string, password: string) =>
    onSignedIn(await api<Me>('POST', '/auth/login', { username, password }))

  return (
    <main className="narrow">
      <img src="/icon.svg" alt="" width="48" height="48" />
      <h1>AquaHub</h1>
      {demo && (
        <section>
          <h2>Look around the demo</h2>
          <p>Every swimmer here is made up. The demo starts over every day, so please don't enter real people.</p>
          <Form submit="Try it as a coach" action={() => signIn('coach', 'demo-password')} />
          <Form submit="Try it as a swimmer" action={() => signIn('swimmer', 'demo-password')} />
        </section>
      )}
      <section>
        <Form submit="Sign in" action={(form) => signIn(text(form, 'username'), String(form.get('password')))}>
          <Field label="Username">
            {(p) => <input {...p} name="username" autoComplete="username" autoCapitalize="none" required />}
          </Field>
          <Field label="Password">
            {(p) => <input {...p} name="password" type="password" autoComplete="current-password" required />}
          </Field>
        </Form>
      </section>
      <p className="quiet">
        Swimmers: your coach gives you your username and first password. <Link to="/privacy">Privacy</Link>
      </p>
    </main>
  )
}
