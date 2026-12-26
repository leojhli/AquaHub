# AquaHub: how it works and why

A web app where a swim coach plans practices, records times and sees each swimmer's progress.

## What it does

| | Coach | Swimmer |
|---|---|---|
| Groups | create, edit, delete | sees own group's name |
| Swimmers | create, edit, delete, issue logins | sees own record |
| Practices | create, copy, print, delete, take attendance | sees own group's practices and own times to hold |
| Times | enter, delete, import, export, rank | sees own times, bests, progress and attendance |
| Coaches | add, remove, reset passwords | |
| Activity log | read | |

There is no public sign-up. A coach creates each swimmer and issues their login, and coaches add each other.

## Decisions

- **One club per installation.** Every coach sees the whole club. Supporting several clubs would mean a club id on every table.
- **SQL by hand, through Spring's `JdbcClient`.** Personal bests and progress are SQL questions, and hand-written queries can be read, explained and measured. JPA would hide them.
- **Session cookies, not tokens in the browser.** The API and the pages share one origin. The cookie is HttpOnly, and changing requests need a CSRF token.
- **Times are whole hundredths of a second.** `1:02.45` is stored as `6245`, so sorting and comparing are exact.
- **An event is distance, stroke and course.** A 100 free in a 25 m pool and one in a 50 m pool have separate personal bests, as in swimming's own records.
- **Practice dates and times are the club's local time.** They are stored without a time zone, so 6:00 AM stays 6:00 AM through clock changes.
- **CSV import is checked first, then saved.** The coach sees every problem row before anything is written. An import can be undone as a unit.
- **Little personal data.** Swimmers may be minors, so the app stores a birth year rather than a birth date, and no contact details. Deleting a swimmer deletes their times and login.

- **Sets are one JSON document on the practice.** They are always read and saved whole. The total distance is stored
  beside them, so a week's list doesn't need to work it out.
- **A pace is a share of race speed.** With a best of 2:10.00 for 200, full speed is 1:05.00 per 100, so 90% is
  1:05.00 / 0.9 = 1:12.2 per 100. The best must come from the same stroke and the same length of pool.
- **A login needs consent on record.** Removing the consent, or marking that a swimmer has left, removes the login.
- **The activity log holds ids, not names.** An entry about deleting a swimmer stays, but no longer says who it was.
  Entries are deleted after a year.
- **The demo can't clear a real club.** It only starts over a database that carries its own marker, which it sets when
  it fills an empty one.

## Not in this version

Several clubs in one installation, relays, splits, coaches limited to some groups, and direct import of Hy-Tek or
SDIF meet files.
