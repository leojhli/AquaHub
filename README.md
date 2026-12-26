# AquaHub

A web app where a swim coach plans practices, records times and sees each swimmer's progress.

Java 21, Spring Boot, PostgreSQL, React, TypeScript, Docker.

## Try it

You need Docker.

```
docker compose up --build
```

Open http://localhost:8080. The sign-in page lets you in as a coach or a swimmer of a made-up club, which starts over
every day. To sign in by hand:

| Username | Password | Sees |
|---|---|---|
| `coach` | `demo-password` | the whole club |
| `swimmer` | `demo-password` | one swimmer's own times and practices |

`docker compose down -v` deletes the demo and its data.

## What it does

**Practices.** Coaches build sets line by line, with the total distance and time adding up as they type. Give a set a
pace, such as 90% of 200 free speed, and each swimmer gets their own time to hold, worked out from their best. Practices
can be printed, copied to the next week, and used to take attendance.

**Times.** Every swimmer has personal bests and a progress chart for each event. Rankings show the club's fastest by
event, group and age. Meet results come in from a CSV file: the coach sees every problem row before saving, and can undo
an import.

**Swimmers and coaches.** Swimmers sign in and see only their own times and their own group's practices. Coaches add
swimmers one at a time or from a CSV file, issue logins, and add other coaches.

**Privacy.** Swimmers may be minors, so the app keeps no contact details or full birth dates. A login needs consent on
record, anyone can download what is held about them, and a log shows what coaches viewed and changed.

[docs/design.md](docs/design.md) explains the main decisions.

## Work on it

Java 21, Maven, Node 22 and Docker.

```
docker compose up -d db
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=demo
cd frontend && npm install && npm run dev      # in a second terminal
```

Open http://localhost:5173. Changes to the pages show up as you save.

Tests:

```
cd backend && mvn test      # starts its own PostgreSQL in Docker
cd frontend && npm test

docker compose up -d --build --wait      # the browser tests use the demo and your own Chrome
cd frontend && npm run e2e
```

GitHub Actions runs all of these on every push.

`./measure-indexes.sh` times the main queries with and without their indexes, on 500,000 made-up swims.

## Import files

### Results

One swim per row, with these columns in any order. There is an [example](frontend/public/results-template.csv).
"Download all times" on the Import page writes the same format.

| Column | |
|---|---|
| First name, Last name | must match a swimmer in the club |
| Birth year | optional, tells apart swimmers with the same name |
| Date | `2026-03-14` |
| Distance | `100` |
| Stroke | Free, Back, Breast, Fly or IM |
| Course | SCM (25 m), LCM (50 m) or SCY (25 yd) |
| Time | `28.31` or `1:02.45` |
| Meet | optional |

### Swimmers

One swimmer per row: First name, Last name and Birth year, then optionally Group, Consent date and Consent by. There is
an [example](frontend/public/swimmers-template.csv).

## Put the demo online

This costs nothing. [Neon](https://neon.com) holds the database, and [Render](https://render.com) runs the app from
`render.yaml`.

1. Create a Neon project in AWS US East (N. Virginia), close to where Render will run the app. Under Connect, choose Java
   and copy the connection string that starts with `jdbc:postgresql://`.
2. Open `https://render.com/deploy?repo=` followed by this repository's address. Paste the string as `DATABASE_URL`.

Render's free plan puts the app to sleep after 15 minutes without visitors, so the first visit after that takes about a
minute.

## Use it with a real club

Get the club's permission first, and consent for each swimmer, from a parent or guardian for anyone under 18.

Give the club its own server and its own new database, separate from the demo, and never set the `demo` profile there.
Use a paid host that doesn't sleep, with HTTPS and automatic database backups that expire.

| Setting | |
|---|---|
| `DATABASE_URL` | `jdbc:postgresql://host/name?user=...&password=...` |
| `FIRST_COACH_USERNAME`, `FIRST_COACH_PASSWORD` | creates the first coach, 10 characters or more |
| `COOKIE_SECURE` | `true`, so that sign-in only works over HTTPS |

Run one copy of the app per club. Sessions and the limit on password guesses live in its memory, so everyone signs in
again after a restart.
