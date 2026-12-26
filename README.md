# Swim Club Tracker

A web app where a swim coach plans practices, records times and sees each swimmer's progress.

Java 21, Spring Boot, PostgreSQL, React, TypeScript, Docker.

## Try it

You need Docker.

```
docker compose up --build
```

Open http://localhost:8080 and sign in to a made-up club:

| Username | Password | Sees |
|---|---|---|
| `coach` | `demo-password` | the whole club |
| `swimmer` | `demo-password` | one swimmer's own times and practices |

`docker compose down -v` deletes the demo and its data.

## What it does

- Coaches and swimmers sign in with different permissions. Swimmers see only their own times and their own group's practices.
- Coaches manage groups, swimmers and practices, and give swimmers their logins.
- Times are recorded by event. Each swimmer has personal bests and a progress chart for every event.
- Meet results come in from a CSV file. The coach sees every problem row before saving, and can undo an import.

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
```

## Results file

One swim per row, with these columns in any order. There is an [example](frontend/public/results-template.csv).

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

## Use it with a real club

Swimmers may be minors, so get the club's permission before you store real names or times.

Run the app without the `demo` profile, on a new database, with these settings:

| Setting | |
|---|---|
| `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` | your PostgreSQL |
| `FIRST_COACH_USERNAME`, `FIRST_COACH_PASSWORD` | creates the first coach, 10 characters or more |
| `COOKIE_SECURE` | `true` when served over HTTPS, which a real club needs |
