import { Link } from 'react-router'
import { useLoad } from '../api'

/** Anyone can read this, signed in or not, so that a family can see it before they agree. */
export function PrivacyPage() {
  const demo = useLoad<{ demo: boolean }>('/demo').data?.demo
  return (
    <article className="prose">
      <h1>Privacy</h1>
      {demo && (
        <p>
          <strong>This is a demo.</strong> Every swimmer and time in it is made up, and it starts over every day. Please
          don't enter real people. The rest of this page describes how AquaHub works when a club uses it.
        </p>
      )}

      <h2>What is stored about a swimmer</h2>
      <ul>
        <li>Name, birth year and training group</li>
        <li>Race times, with the date and meet</li>
        <li>Which practices they came to</li>
        <li>Who agreed to this, and when</li>
        <li>A username and a scrambled password, if they have a login</li>
        <li>The date they left the club, once they have</li>
      </ul>
      <p>Full birth dates, addresses, phone numbers, emails, photos and health details are not stored.</p>

      <h2>Why</h2>
      <p>To plan practices, follow each swimmer's progress and choose race entries. It isn't used for anything else.</p>

      <h2>Who can see it</h2>
      <p>
        The club's coaches can see every swimmer. A swimmer can see only their own times and attendance, and their own
        group's practices. The club keeps a log of what coaches view and change for one year.
      </p>
      <p>
        AquaHub has no advertising and no visitor tracking. It uses only the cookies that keep you signed in and protect
        you while you are.
      </p>

      <h2>Your choices</h2>
      <ul>
        <li>
          <strong>See it.</strong> A signed-in swimmer can download everything held about them from their own page. A
          coach can do the same for a family.
        </li>
        <li>
          <strong>Correct it.</strong> Ask a coach to fix anything that is wrong.
        </li>
        <li>
          <strong>Delete it.</strong> Ask the club to delete a swimmer. Their details, times, attendance and login are
          removed at once. Copies in the club's backups go when those backups expire.
        </li>
      </ul>

      <h2>Who is responsible</h2>
      <p>
        The club that runs this copy of AquaHub decides what is entered and how long it is kept. Ask the club where the
        data is hosted, or who to contact about privacy.
      </p>
      <p>
        <Link to="/">Back to AquaHub</Link>
      </p>
    </article>
  )
}
