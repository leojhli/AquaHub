create table training_group (
    id          bigint generated always as identity primary key,
    name        text not null,
    description text not null default ''
);
create unique index training_group_name_key on training_group (lower(name));

-- Swimmers may be minors: a birth year is enough to tell two people apart
-- and to work out an age group, so no birth date or contact details are kept.
create table swimmer (
    id         bigint generated always as identity primary key,
    first_name text not null,
    last_name  text not null,
    birth_year int  not null,
    group_id   bigint references training_group (id)
);
create index swimmer_group_idx on swimmer (group_id);

create table app_user (
    id                   bigint generated always as identity primary key,
    username             text    not null,
    password_hash        text    not null,
    role                 text    not null check (role in ('COACH', 'SWIMMER')),
    display_name         text    not null,
    swimmer_id           bigint unique references swimmer (id) on delete cascade,
    must_change_password boolean not null default false,
    -- Goes up on every password change, which signs out older sessions.
    credentials_version  int     not null default 1,
    check ((role = 'SWIMMER') = (swimmer_id is not null))
);
create unique index app_user_username_key on app_user (lower(username));

-- Dates and times are the club's local time, so a 6:00 practice stays at 6:00
-- when the clocks change.
create table practice (
    id               bigint generated always as identity primary key,
    group_id         bigint not null references training_group (id),
    title            text   not null,
    practice_date    date   not null,
    start_time       time   not null,
    duration_minutes int    not null check (duration_minutes between 1 and 600),
    location         text   not null default '',
    plan             text   not null default ''
);
create index practice_group_date_idx on practice (group_id, practice_date);

-- SCM: 25 m pool. LCM: 50 m pool. SCY: 25 yard pool.
create table event (
    id       int generated always as identity primary key,
    distance int  not null check (distance > 0),
    stroke   text not null check (stroke in ('FREE', 'BACK', 'BREAST', 'FLY', 'IM')),
    course   text not null check (course in ('SCM', 'LCM', 'SCY')),
    unique (distance, stroke, course)
);

insert into event (course, stroke, distance)
select c.course, 'FREE', d
from (values ('SCM'), ('LCM')) as c (course), unnest(array [50, 100, 200, 400, 800, 1500]) as d
union all
select 'SCY', 'FREE', d from unnest(array [50, 100, 200, 500, 1000, 1650]) as d
union all
select c.course, s.stroke, d
from (values ('SCM'), ('LCM'), ('SCY')) as c (course),
     (values ('BACK'), ('BREAST'), ('FLY')) as s (stroke),
     unnest(array [50, 100, 200]) as d
union all
select c.course, 'IM', d
from (values ('SCM'), ('LCM'), ('SCY')) as c (course), unnest(array [100, 200, 400]) as d
where not (c.course = 'LCM' and d = 100);

create table time_import (
    id          bigint generated always as identity primary key,
    file_name   text        not null,
    imported_at timestamptz not null default now(),
    imported_by bigint references app_user (id) on delete set null
);

create table swim_time (
    id         bigint generated always as identity primary key,
    swimmer_id bigint not null references swimmer (id) on delete cascade,
    event_id   int    not null references event (id),
    -- Whole hundredths of a second: 1:02.45 is 6245.
    time_cs    int    not null check (time_cs > 0),
    swum_on    date   not null,
    meet       text   not null default '',
    import_id  bigint references time_import (id) on delete cascade,
    -- Lets the same results file be imported twice without doubling the times.
    -- It also serves lookups by swimmer and event.
    unique (swimmer_id, event_id, swum_on, time_cs, meet)
);
create index swim_time_import_idx on swim_time (import_id);
