package app.aquahub.times;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class TimeRepository {
    /**
     * One swim. {@code previousBestCs} is the swimmer's best in the event before this swim, or null if
     * this was their first. The swim was a personal best when it beat that.
     */
    public record SwimTime(long id, int eventId, int timeCs, LocalDate swumOn, String meet, Integer previousBestCs) {}

    /** {@code firstCs} is the earliest recorded time in the event, to show how far the swimmer has come. */
    public record PersonalBest(int eventId, int timeCs, LocalDate swumOn, String meet, int swims, int firstCs) {}

    public record RecentBest(
            long id,
            long swimmerId,
            String swimmerName,
            int eventId,
            int timeCs,
            int previousBestCs,
            LocalDate swumOn,
            String meet) {}

    /** A swimmer's best in one event. */
    public record SwimmerBest(
            long swimmerId, String swimmerName, int birthYear, int eventId, int timeCs, LocalDate swumOn) {}

    /** Practices the swimmer was marked at, and how many of them they came to. */
    public record AttendanceCount(int marked, int present) {}

    private final JdbcClient db;

    TimeRepository(JdbcClient db) {
        this.db = db;
    }

    public List<Event> events() {
        return db.sql("""
                select id, distance, stroke, course from event
                order by array_position(array ['SCM', 'LCM', 'SCY'], course),
                         array_position(array ['FREE', 'BACK', 'BREAST', 'FLY', 'IM'], stroke), distance
                """).query(Event.class).list();
    }

    Optional<Event> event(int id) {
        return db.sql("select id, distance, stroke, course from event where id = :id")
                .param("id", id)
                .query(Event.class)
                .optional();
    }

    List<SwimTime> forSwimmer(long swimmerId) {
        return db.sql("""
                select id, event_id, time_cs, swum_on, meet,
                       min(time_cs) over (
                           partition by event_id order by swum_on, id
                           rows between unbounded preceding and 1 preceding
                       ) as previous_best_cs
                from swim_time
                where swimmer_id = :swimmerId
                order by swum_on desc, id desc
                """).param("swimmerId", swimmerId).query(SwimTime.class).list();
    }

    List<PersonalBest> bests(long swimmerId) {
        return db.sql("""
                select distinct on (event_id)
                       event_id, time_cs, swum_on, meet,
                       count(*) over (partition by event_id) as swims,
                       first_value(time_cs) over (partition by event_id order by swum_on, id) as first_cs
                from swim_time
                where swimmer_id = :swimmerId
                order by event_id, time_cs, swum_on, id
                """).param("swimmerId", swimmerId).query(PersonalBest.class).list();
    }

    /** Every current swimmer's best in one event, fastest first. */
    List<SwimmerBest> ranking(int eventId) {
        return db.sql("""
                select s.id as swimmer_id, s.first_name || ' ' || s.last_name as swimmer_name, s.birth_year,
                       b.event_id, b.time_cs, b.swum_on
                from (
                    select distinct on (swimmer_id) swimmer_id, event_id, time_cs, swum_on
                    from swim_time
                    where event_id = :eventId
                    order by swimmer_id, time_cs, swum_on
                ) b
                join swimmer s on s.id = b.swimmer_id
                where s.left_on is null
                order by b.time_cs, b.swum_on, s.id
                """).param("eventId", eventId).query(SwimmerBest.class).list();
    }

    /** The bests of everyone in a group for one kind of pool, to work out practice paces. */
    List<SwimmerBest> groupBests(long groupId, Event.Course course) {
        return db.sql("""
                select distinct on (s.last_name, s.first_name, s.id, t.event_id)
                       s.id as swimmer_id, s.first_name || ' ' || s.last_name as swimmer_name, s.birth_year,
                       t.event_id, t.time_cs, t.swum_on
                from swimmer s
                join swim_time t on t.swimmer_id = s.id
                join event e on e.id = t.event_id
                where s.group_id = :groupId and e.course = :course
                order by s.last_name, s.first_name, s.id, t.event_id, t.time_cs, t.swum_on
                """)
                .param("groupId", groupId)
                .param("course", course.name())
                .query(SwimmerBest.class)
                .list();
    }

    AttendanceCount attendance(long swimmerId, LocalDate since) {
        return db.sql("""
                select count(*) as marked, count(*) filter (where a.present) as present
                from attendance a
                join practice p on p.id = a.practice_id
                where a.swimmer_id = :swimmerId and p.practice_date >= :since
                """).param("swimmerId", swimmerId).param("since", since).query(AttendanceCount.class).single();
    }

    /** Swims since a date that beat the swimmer's earlier best. A first swim in an event doesn't count. */
    List<RecentBest> recentBests(LocalDate since, int limit) {
        return db.sql("""
                select t.id, t.swimmer_id, s.first_name || ' ' || s.last_name as swimmer_name,
                       t.event_id, t.time_cs, earlier.best as previous_best_cs, t.swum_on, t.meet
                from swim_time t
                join swimmer s on s.id = t.swimmer_id
                cross join lateral (
                    select min(p.time_cs) as best
                    from swim_time p
                    where p.swimmer_id = t.swimmer_id and p.event_id = t.event_id
                      and (p.swum_on, p.id) < (t.swum_on, t.id)
                ) earlier
                where t.swum_on >= :since and t.time_cs < earlier.best
                order by t.swum_on desc, t.id desc
                limit :limit
                """).param("since", since).param("limit", limit).query(RecentBest.class).list();
    }

    /** Returns false if the same swim is already stored. {@code importId} is null for a typed-in time. */
    public boolean add(long swimmerId, int eventId, int timeCs, LocalDate swumOn, String meet, Long importId) {
        return db.sql("""
                insert into swim_time (swimmer_id, event_id, time_cs, swum_on, meet, import_id)
                values (:swimmerId, :eventId, :timeCs, :swumOn, :meet, :importId)
                on conflict (swimmer_id, event_id, swum_on, time_cs, meet) do nothing
                """)
                .param("swimmerId", swimmerId)
                .param("eventId", eventId)
                .param("timeCs", timeCs)
                .param("swumOn", swumOn)
                .param("meet", meet)
                .param("importId", importId, java.sql.Types.BIGINT)
                .update() == 1;
    }

    public boolean exists(long swimmerId, int eventId, int timeCs, LocalDate swumOn, String meet) {
        return db.sql("""
                select exists (
                    select 1 from swim_time
                    where swimmer_id = :swimmerId and event_id = :eventId and time_cs = :timeCs
                      and swum_on = :swumOn and meet = :meet)
                """)
                .param("swimmerId", swimmerId)
                .param("eventId", eventId)
                .param("timeCs", timeCs)
                .param("swumOn", swumOn)
                .param("meet", meet)
                .query(Boolean.class)
                .single();
    }

    boolean delete(long swimmerId, long timeId) {
        return db.sql("delete from swim_time where id = :id and swimmer_id = :swimmerId")
                .param("id", timeId)
                .param("swimmerId", swimmerId)
                .update() == 1;
    }
}
