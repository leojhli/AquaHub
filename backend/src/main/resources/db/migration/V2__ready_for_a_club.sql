-- The sets are always read and written together with their practice, so they are one JSON document
-- rather than two more tables. The total is kept beside them so that lists don't have to work it out.
alter table practice rename column plan to notes;
alter table practice
    add column course   text  not null default 'SCM' check (course in ('SCM', 'LCM', 'SCY')),
    add column sets     jsonb not null default '[]',
    add column distance int   not null default 0;

create table attendance (
    practice_id bigint  not null references practice (id) on delete cascade,
    swimmer_id  bigint  not null references swimmer (id) on delete cascade,
    present     boolean not null,
    primary key (practice_id, swimmer_id)
);
create index attendance_swimmer_idx on attendance (swimmer_id);

-- Ranking one event reads only that event's times, already sorted within each swimmer.
create index swim_time_event_idx on swim_time (event_id, swimmer_id, time_cs);
-- Recent personal bests start from the newest swims.
create index swim_time_swum_on_idx on swim_time (swum_on);

-- The demo's logins are public, so nobody may change their passwords and lock out the next visitor.
alter table app_user add column fixed_password boolean not null default false;

-- Has a row only in a database that the demo created. The demo never clears any other database.
create table demo_club (created_at timestamptz not null default now());

-- Who agreed to a swimmer's data being kept, and when. A login needs this first.
-- left_on lets the club find and delete people who have moved on.
alter table swimmer
    add column consent_on date,
    add column consent_by text not null default '',
    add column left_on    date,
    add check ((consent_on is null) = (consent_by = ''));

-- What coaches looked at and changed. It holds no swimmer names, and the ids have no foreign key,
-- so an entry about deleting a swimmer outlives the swimmer without identifying them.
create table activity (
    id         bigint generated always as identity primary key,
    at         timestamptz not null default now(),
    coach      text        not null,
    action     text        not null,
    swimmer_id bigint
);
create index activity_at_idx on activity (at);
