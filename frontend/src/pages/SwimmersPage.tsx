import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { api, type Group, type Swimmer, useLoad } from '../api'
import { formatDay, isoDay } from '../format'
import { Dialog, Field, Form, Loaded, text } from '../ui'

export function SwimmersPage() {
  const swimmers = useLoad<Swimmer[]>('/swimmers')
  const groups = useLoad<Group[]>('/groups')
  const [params, setParams] = useSearchParams()
  const [search, setSearch] = useState('')
  const [adding, setAdding] = useState(false)
  const navigate = useNavigate()
  const group = params.get('group') ?? ''

  return (
    <>
      <div className="title">
        <h1>Swimmers</h1>
        <button type="button" className="primary" onClick={() => setAdding(true)}>
          Add swimmer
        </button>
      </div>
      <div className="filters">
        <Field label="Search by name">
          {(p) => <input {...p} type="search" value={search} onChange={(e) => setSearch(e.target.value)} />}
        </Field>
        <Field label="Group">
          {(p) => (
            <select
              {...p}
              value={group}
              onChange={(e) => setParams(e.target.value ? { group: e.target.value } : {}, { replace: true })}
            >
              <option value="">All groups</option>
              <option value="left">Left the club</option>
              {groups.data?.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.name}
                </option>
              ))}
            </select>
          )}
        </Field>
      </div>
      <Loaded from={swimmers}>
        {(all) => {
          const shown = all.filter(
            (s) =>
              (group === 'left' ? s.leftOn : !s.leftOn && (!group || String(s.groupId) === group)) &&
              `${s.firstName} ${s.lastName}`.toLowerCase().includes(search.trim().toLowerCase()),
          )
          if (all.length === 0)
            return (
              <p>
                No swimmers yet. Add one, or <Link to="/import?of=swimmers">import a list</Link>.
              </p>
            )
          if (shown.length === 0) return <p>No swimmers match.</p>
          return (
            <section className="scroll">
              <table>
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Group</th>
                    <th>Birth year</th>
                    <th>Consent</th>
                    <th>Login</th>
                  </tr>
                </thead>
                <tbody>
                  {shown.map((s) => (
                    <tr key={s.id}>
                      <td>
                        <Link to={`/swimmers/${s.id}`}>
                          {s.firstName} {s.lastName}
                        </Link>
                      </td>
                      <td>{s.leftOn ? `Left ${formatDay(s.leftOn)}` : (s.groupName ?? 'None')}</td>
                      <td className="time">{s.birthYear}</td>
                      <td>
                        {s.consentOn ? formatDay(s.consentOn) : <span className="badge problem">Not recorded</span>}
                      </td>
                      <td>{s.username ?? 'None'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>
          )
        }}
      </Loaded>
      {adding && (
        <SwimmerDialog
          groupId={Number(group) || null}
          onClose={() => setAdding(false)}
          onSaved={(s) => navigate(`/swimmers/${s.id}`)}
        />
      )}
    </>
  )
}

export function SwimmerDialog({
  swimmer,
  groupId = null,
  onClose,
  onSaved,
}: {
  swimmer?: Swimmer
  groupId?: number | null
  onClose: () => void
  onSaved: (swimmer: Swimmer) => void
}) {
  const groups = useLoad<Group[]>('/groups')
  return (
    <Dialog title={swimmer ? 'Edit swimmer' : 'Add swimmer'} onClose={onClose}>
      <Loaded from={groups}>
        {(list) => (
          <Form
            submit={swimmer ? 'Save swimmer' : 'Add swimmer'}
            onCancel={onClose}
            action={async (form) => {
              const input = {
                firstName: text(form, 'firstName'),
                lastName: text(form, 'lastName'),
                birthYear: Number(form.get('birthYear')),
                groupId: Number(form.get('groupId')) || null,
                consentOn: text(form, 'consentOn') || null,
                consentBy: text(form, 'consentBy'),
                leftOn: text(form, 'leftOn') || null,
              }
              const saved = await (swimmer
                ? api<Swimmer>('PUT', `/swimmers/${swimmer.id}`, input)
                : api<Swimmer>('POST', '/swimmers', input))
              onClose()
              onSaved(saved)
            }}
          >
            <Field label="First name">
              {(p) => <input {...p} name="firstName" defaultValue={swimmer?.firstName} maxLength={80} required />}
            </Field>
            <Field label="Last name">
              {(p) => <input {...p} name="lastName" defaultValue={swimmer?.lastName} maxLength={80} required />}
            </Field>
            <Field label="Birth year">
              {(p) => (
                <input
                  {...p}
                  name="birthYear"
                  type="number"
                  min={1900}
                  max={new Date().getFullYear()}
                  defaultValue={swimmer?.birthYear}
                  required
                />
              )}
            </Field>
            <Field label="Group">
              {(p) => (
                <select {...p} name="groupId" defaultValue={(swimmer ? swimmer.groupId : groupId) ?? ''}>
                  <option value="">None</option>
                  {list.map((g) => (
                    <option key={g.id} value={g.id}>
                      {g.name}
                    </option>
                  ))}
                </select>
              )}
            </Field>
            <div className="side-by-side wide">
              <Field label="Consent given on">
                {(p) => (
                  <input
                    {...p}
                    name="consentOn"
                    type="date"
                    max={isoDay(new Date())}
                    defaultValue={swimmer?.consentOn ?? ''}
                  />
                )}
              </Field>
              <Field label="Consent given by">
                {(p) => <input {...p} name="consentBy" defaultValue={swimmer?.consentBy} maxLength={120} />}
              </Field>
            </div>
            <p className="quiet">
              For anyone under 18, ask a parent or guardian. The <Link to="/privacy">privacy page</Link> says what they
              agree to. Clearing it removes the swimmer's login.
            </p>
            {swimmer && (
              <Field label="Left the club on" hint="Takes them out of their group and removes their login. Their times stay until you delete them.">
                {(p) => <input {...p} name="leftOn" type="date" defaultValue={swimmer.leftOn ?? ''} />}
              </Field>
            )}
          </Form>
        )}
      </Loaded>
    </Dialog>
  )
}
