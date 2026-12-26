import { useState } from 'react'
import { Link } from 'react-router'
import { api, type Group, useLoad } from '../api'
import { count } from '../format'
import { Confirm, Dialog, Field, Form, Loaded, text } from '../ui'

export function GroupsPage() {
  const groups = useLoad<Group[]>('/groups')
  const [editing, setEditing] = useState<Group | 'new'>()
  const [deleting, setDeleting] = useState<Group>()

  return (
    <>
      <div className="title">
        <h1>Groups</h1>
        <button type="button" className="primary" onClick={() => setEditing('new')}>
          Add group
        </button>
      </div>
      <Loaded from={groups}>
        {(list) =>
          list.length === 0 ? (
            <section>
              <p>No groups yet. Add one for each squad that trains together, then put swimmers in it.</p>
            </section>
          ) : (
            <section>
              <ul className="rows">
                {list.map((g) => (
                  <li key={g.id}>
                    <div>
                      <strong>{g.name}</strong>
                      <span className="quiet">{g.description}</span>
                      <Link to={`/swimmers?group=${g.id}`}>{count(g.swimmerCount, 'swimmer')}</Link>
                    </div>
                    <div className="actions">
                      <button type="button" onClick={() => setEditing(g)} aria-label={`Edit ${g.name}`}>
                        Edit
                      </button>
                      <button type="button" onClick={() => setDeleting(g)} aria-label={`Delete ${g.name}`}>
                        Delete
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            </section>
          )
        }
      </Loaded>
      {editing && (
        <GroupDialog
          group={editing === 'new' ? undefined : editing}
          onClose={() => setEditing(undefined)}
          onSaved={groups.reload}
        />
      )}
      {deleting && (
        <Confirm
          title={`Delete ${deleting.name}?`}
          confirm="Delete group"
          onClose={() => setDeleting(undefined)}
          action={async () => {
            await api('DELETE', `/groups/${deleting.id}`)
            setDeleting(undefined)
            groups.reload()
          }}
        >
          Only a group with no swimmers and no practices can be deleted.
        </Confirm>
      )}
    </>
  )
}

function GroupDialog({ group, onClose, onSaved }: { group?: Group; onClose: () => void; onSaved: () => void }) {
  return (
    <Dialog title={group ? 'Edit group' : 'Add group'} onClose={onClose}>
      <Form
        submit={group ? 'Save group' : 'Add group'}
        onCancel={onClose}
        action={async (form) => {
          const input = { name: text(form, 'name'), description: text(form, 'description') }
          await (group ? api('PUT', `/groups/${group.id}`, input) : api('POST', '/groups', input))
          onSaved()
          onClose()
        }}
      >
        <Field label="Name">
          {(p) => <input {...p} name="name" defaultValue={group?.name} maxLength={80} required />}
        </Field>
        <Field label="Description (optional)">
          {(p) => <input {...p} name="description" defaultValue={group?.description} maxLength={500} />}
        </Field>
      </Form>
    </Dialog>
  )
}
