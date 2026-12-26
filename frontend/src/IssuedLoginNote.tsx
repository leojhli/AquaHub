import type { IssuedLogin } from './api'

export function IssuedLoginNote({ login, name, onDone }: { login: IssuedLogin; name: string; onDone: () => void }) {
  return (
    <>
      <p>
        Give these to {name}. The password is shown only once, and they will choose their own when they sign in.
      </p>
      <dl className="credentials">
        <dt>Username</dt>
        <dd>{login.username}</dd>
        <dt>Temporary password</dt>
        <dd>{login.temporaryPassword}</dd>
      </dl>
      <div className="actions">
        <button type="button" className="primary" onClick={onDone}>
          Done
        </button>
      </div>
    </>
  )
}
