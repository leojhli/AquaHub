# Swim Club Tracker: first version

A web app where a swim coach plans practices, records times and sees each swimmer's progress.

## What it does

| | Coach | Swimmer |
|---|---|---|
| Groups | create, edit, delete | sees own group's name |
| Swimmers | create, edit, delete, issue logins | sees own record |
| Practices | create, edit, delete | sees own group's practices |
| Times | enter, delete, import from CSV | sees own times, bests and progress |

There is no public sign-up. A coach creates each swimmer and issues their login.

## Decisions

- **One club per installation.** Every coach sees the whole club. Supporting several clubs would mean a club id on every table.
- **SQL by hand, through Spring's `JdbcClient`.** Personal bests and progress are SQL questions, and hand-written queries can be read, explained and measured. JPA would hide them.
- **Session cookies, not tokens in the browser.** The API and the pages share one origin. The cookie is HttpOnly, and changing requests need a CSRF token.
- **Times are whole hundredths of a second.** `1:02.45` is stored as `6245`, so sorting and comparing are exact.
- **An event is distance, stroke and course.** A 100 free in a 25 m pool and one in a 50 m pool have separate personal bests, as in swimming's own records.
- **Practice dates and times are the club's local time.** They are stored without a time zone, so 6:00 AM stays 6:00 AM through clock changes.
- **CSV import is checked first, then saved.** The coach sees every problem row before anything is written. An import can be undone as a unit.
- **Little personal data.** Swimmers may be minors, so the app stores a birth year rather than a birth date, and no contact details. Deleting a swimmer deletes their times and login.

## Not in this version

Set builder, live deployment, several clubs, relays, attendance and splits.
