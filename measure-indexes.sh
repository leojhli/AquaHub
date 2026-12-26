#!/bin/sh
# Times AquaHub's main queries with and without the indexes they rely on.
#
#   docker compose up -d db
#   ./measure-indexes.sh            # 500,000 made-up swims
#   ./measure-indexes.sh 2000000    # or any other number
#
# It uses a separate database, aquahub_measure, and removes it afterwards.
set -eu
cd "$(dirname "$0")"
swims=${1:-500000}
runs=15

admin() { docker compose exec -T db psql -qX -v ON_ERROR_STOP=1 -U aquahub -d postgres "$@"; }
sql() { docker compose exec -T db psql -qXAt -v ON_ERROR_STOP=1 -U aquahub -d aquahub_measure "$@"; }

admin -c 'drop database if exists aquahub_measure' -c 'create database aquahub_measure' 2>/dev/null
trap "admin -c 'drop database if exists aquahub_measure'" EXIT

cat backend/src/main/resources/db/migration/V*.sql | sql
echo "Adding $swims made-up swims..."
sql <<SQL
insert into training_group (name) select 'Group ' || g from generate_series(1, 20) g;
insert into swimmer (first_name, last_name, birth_year, group_id)
select 'First' || s, 'Last' || s, 2005 + s % 12, 1 + s % 20 from generate_series(1, greatest(100, $swims / 250)) s;
select setseed(0.5);
insert into swim_time (swimmer_id, event_id, time_cs, swum_on)
select 1 + floor(random() * (select count(*) from swimmer))::int,
       1 + floor(random() * (select count(*) from event))::int,
       3000 + floor(random() * 90000)::int,
       current_date - floor(random() * 3650)::int
from generate_series(1, $swims)
on conflict do nothing;
vacuum analyze;
SQL
echo "Stored $(sql -c 'select count(*) from swim_time') swims for $(sql -c 'select count(*) from swimmer') swimmers."

bests="select distinct on (event_id) event_id, time_cs, swum_on, meet,
         count(*) over (partition by event_id),
         first_value(time_cs) over (partition by event_id order by swum_on, id)
       from swim_time where swimmer_id = 42 order by event_id, time_cs, swum_on, id"
ranking="select s.id, b.time_cs, b.swum_on
         from (select distinct on (swimmer_id) swimmer_id, event_id, time_cs, swum_on
               from swim_time where event_id = 7 order by swimmer_id, time_cs, swum_on) b
         join swimmer s on s.id = b.swimmer_id where s.left_on is null order by b.time_cs, b.swum_on, s.id"

# The median time in milliseconds, after one run to warm up.
median() {
  {
    echo "$1 \\g /dev/null"
    i=0
    while [ $i -lt $runs ]; do
      echo "explain (analyze, timing off, summary on) $1;"
      i=$((i + 1))
    done
  } | sql | sed -n 's/^Execution Time: \(.*\) ms$/\1/p' | sort -n | sed -n "$(((runs + 1) / 2))p"
}

bests_with=$(median "$bests")
ranking_with=$(median "$ranking")
sql <<SQL
alter table swim_time drop constraint swim_time_swimmer_id_event_id_swum_on_time_cs_meet_key;
drop index swim_time_event_idx;
SQL
bests_without=$(median "$bests")
ranking_without=$(median "$ranking")

echo
echo "Median of $runs runs, in milliseconds"
printf '%-32s %12s %12s\n' '' 'no index' 'with index'
printf '%-32s %12s %12s\n' "One swimmer's personal bests" "$bests_without" "$bests_with"
printf '%-32s %12s %12s\n' "Club ranking for one event" "$ranking_without" "$ranking_with"
