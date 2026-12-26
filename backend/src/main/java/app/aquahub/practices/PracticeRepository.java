package app.aquahub.practices;

import app.aquahub.practices.PracticeSets.Block;
import app.aquahub.times.Event.Course;
import app.aquahub.web.InvalidInputException;
import app.aquahub.web.NotFoundException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class PracticeRepository {
    record Practice(
            long id,
            long groupId,
            String groupName,
            String title,
            LocalDate practiceDate,
            LocalTime startTime,
            int durationMinutes,
            String location,
            String notes,
            Course course,
            List<Block> sets,
            int distance) {}

    /** {@code present} is null until attendance is taken. */
    record Attendance(long swimmerId, String swimmerName, Boolean present) {}

    private static final String SELECT_PRACTICE = """
            select p.id, p.group_id, g.name as group_name, p.title, p.practice_date, p.start_time,
                   p.duration_minutes, p.location, p.notes, p.course, p.sets, p.distance
            from practice p
            join training_group g on g.id = p.group_id
            """;

    private static final TypeReference<List<Block>> BLOCKS = new TypeReference<>() {};

    private final JdbcClient db;
    private final JsonMapper json;

    PracticeRepository(JdbcClient db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    List<Practice> list(LocalDate from, LocalDate to) {
        return db.sql(SELECT_PRACTICE + """
                where p.practice_date between :from and :to
                order by p.practice_date, p.start_time, g.name
                """).param("from", from).param("to", to).query(this::read).list();
    }

    List<Practice> listForSwimmer(LocalDate from, LocalDate to, long swimmerId) {
        return db.sql(SELECT_PRACTICE + """
                where p.practice_date between :from and :to
                  and p.group_id = (select s.group_id from swimmer s where s.id = :swimmerId)
                order by p.practice_date, p.start_time
                """)
                .param("from", from)
                .param("to", to)
                .param("swimmerId", swimmerId)
                .query(this::read)
                .list();
    }

    Practice get(long id) {
        return db.sql(SELECT_PRACTICE + "where p.id = :id")
                .param("id", id)
                .query(this::read)
                .optional()
                .orElseThrow(() -> new NotFoundException("Practice"));
    }

    public long create(PracticeInput input) {
        try {
            return bind(db.sql("""
                    insert into practice (group_id, title, practice_date, start_time, duration_minutes, location, notes,
                                          course, sets, distance)
                    values (:groupId, :title, :date, :start, :minutes, :location, :notes,
                            :course, :sets::jsonb, :distance)
                    returning id
                    """), input).query(Long.class).single();
        } catch (DataIntegrityViolationException e) {
            throw noSuchGroup();
        }
    }

    void update(long id, PracticeInput input) {
        try {
            bind(db.sql("""
                    update practice
                    set group_id = :groupId, title = :title, practice_date = :date, start_time = :start,
                        duration_minutes = :minutes, location = :location, notes = :notes,
                        course = :course, sets = :sets::jsonb, distance = :distance
                    where id = :id
                    """), input).param("id", id).update();
        } catch (DataIntegrityViolationException e) {
            throw noSuchGroup();
        }
    }

    void delete(long id) {
        if (db.sql("delete from practice where id = :id").param("id", id).update() == 0) {
            throw new NotFoundException("Practice");
        }
    }

    /**
     * Copies seven days of practices to a later week and returns how many were added. A group that already
     * has a practice at the same day and time keeps it, so copying twice does no harm.
     */
    int copyWeek(LocalDate from, LocalDate to) {
        return db.sql("""
                insert into practice (group_id, title, practice_date, start_time, duration_minutes, location, notes,
                                      course, sets, distance)
                select p.group_id, p.title, p.practice_date + (:to::date - :from::date), p.start_time,
                       p.duration_minutes, p.location, p.notes, p.course, p.sets, p.distance
                from practice p
                where p.practice_date between :from::date and :from::date + 6
                  and not exists (
                      select 1 from practice q
                      where q.group_id = p.group_id and q.start_time = p.start_time
                        and q.practice_date = p.practice_date + (:to::date - :from::date))
                """).param("from", from).param("to", to).update();
    }

    /** Everyone in the group now, and anyone who was marked at the time and has since moved. */
    List<Attendance> attendance(long practiceId) {
        return db.sql("""
                select s.id as swimmer_id, s.first_name || ' ' || s.last_name as swimmer_name, a.present
                from practice p
                join swimmer s on s.group_id = p.group_id
                    or s.id in (select swimmer_id from attendance where practice_id = p.id)
                left join attendance a on a.practice_id = p.id and a.swimmer_id = s.id
                where p.id = :id
                order by s.last_name, s.first_name, s.id
                """).param("id", practiceId).query(Attendance.class).list();
    }

    @Transactional
    public void takeAttendance(long practiceId, Set<Long> presentIds) {
        for (Attendance a : attendance(practiceId)) {
            db.sql("""
                    insert into attendance (practice_id, swimmer_id, present) values (:practice, :swimmer, :present)
                    on conflict (practice_id, swimmer_id) do update set present = excluded.present
                    """)
                    .param("practice", practiceId)
                    .param("swimmer", a.swimmerId())
                    .param("present", presentIds.contains(a.swimmerId()))
                    .update();
        }
    }

    private Practice read(ResultSet row, int rowNumber) throws SQLException {
        return new Practice(
                row.getLong("id"),
                row.getLong("group_id"),
                row.getString("group_name"),
                row.getString("title"),
                row.getObject("practice_date", LocalDate.class),
                row.getObject("start_time", LocalTime.class),
                row.getInt("duration_minutes"),
                row.getString("location"),
                row.getString("notes"),
                Course.valueOf(row.getString("course")),
                json.readValue(row.getString("sets"), BLOCKS),
                row.getInt("distance"));
    }

    private StatementSpec bind(StatementSpec sql, PracticeInput input) {
        return sql.param("groupId", input.groupId())
                .param("title", input.title())
                .param("date", input.practiceDate())
                .param("start", input.startTime())
                .param("minutes", input.durationMinutes())
                .param("location", input.location())
                .param("notes", input.notes())
                .param("course", input.course().name())
                .param("sets", json.writeValueAsString(input.sets()))
                .param("distance", PracticeSets.distance(input.sets()));
    }

    private static InvalidInputException noSuchGroup() {
        return new InvalidInputException("That group no longer exists.");
    }
}
