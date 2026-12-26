import { type FormEvent, type ReactNode, useEffect, useId, useRef, useState } from 'react'
import { messageOf } from './api'

export function ErrorNote({ children }: { children: ReactNode }) {
  return children ? (
    <p className="error" role="alert">
      {children}
    </p>
  ) : null
}

/** Shows an error, a loading line, or the content once there is data. */
export function Loaded<T>({
  from,
  children,
}: {
  from: { data?: T; error?: string }
  children: (data: T) => ReactNode
}) {
  if (from.error) return <ErrorNote>{from.error}</ErrorNote>
  if (from.data === undefined) return <p className="quiet">Loading…</p>
  return children(from.data)
}

export function Field({
  label,
  hint,
  children,
}: {
  label: string
  hint?: string
  children: (props: { id: string; 'aria-describedby'?: string }) => ReactNode
}) {
  const id = useId()
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {children({ id, 'aria-describedby': hint && `${id}-hint` })}
      {hint && (
        <small id={`${id}-hint`} className="quiet">
          {hint}
        </small>
      )}
    </div>
  )
}

/** A form that shows what the server said if it refuses, and can't be sent twice at once. */
export function Form({
  action,
  submit,
  danger,
  onCancel,
  children,
}: {
  action: (form: FormData) => Promise<void>
  submit: string
  danger?: boolean
  onCancel?: () => void
  children?: ReactNode
}) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function send(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = new FormData(e.currentTarget)
    setBusy(true)
    setError('')
    try {
      await action(form)
    } catch (e) {
      setError(messageOf(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={send}>
      {children}
      <ErrorNote>{error}</ErrorNote>
      <div className="actions">
        <button type="submit" className={danger ? 'danger' : 'primary'} disabled={busy}>
          {submit}
        </button>
        {onCancel && (
          <button type="button" onClick={onCancel}>
            Cancel
          </button>
        )}
      </div>
    </form>
  )
}

export function Dialog({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  useEffect(() => ref.current?.showModal(), [])
  return (
    <dialog ref={ref} aria-labelledby={titleId} onClose={onClose}>
      <h2 id={titleId}>{title}</h2>
      {children}
    </dialog>
  )
}

export function Confirm({
  title,
  confirm,
  action,
  onClose,
  children,
}: {
  title: string
  confirm: string
  action: () => Promise<void>
  onClose: () => void
  children: ReactNode
}) {
  return (
    <Dialog title={title} onClose={onClose}>
      <p>{children}</p>
      <Form action={action} submit={confirm} danger onCancel={onClose} />
    </Dialog>
  )
}

/** Reads a text field of a submitted form. */
export function text(form: FormData, name: string) {
  return String(form.get(name) ?? '').trim()
}
