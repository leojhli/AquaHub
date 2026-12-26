package app.swimclub.practices;

import app.swimclub.auth.ClubUser;
import app.swimclub.auth.Role;
import app.swimclub.web.InvalidInputException;
import app.swimclub.web.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/practices")
class PracticeController {
    record Practice(
            long id,
            long groupId,
            String groupName,
            String title,
            LocalDate practiceDate,
            LocalTime startTime,
            int durationMinutes,
            String location,
            String plan) {}

    record PracticeInput(
            @NotNull(message = "Choose a group.") Long groupId,
            @NotBlank(message = "Give the practice a title.")
                    @Size(max = 120, message = "Keep the title under 120 characters.")
                    String title,
            @NotNull(message = "Choose a date.") LocalDate practiceDate,
            @NotNull(message = "Choose a start time.") LocalTime startTime,
            @NotNull(message = "Enter how long the practice lasts.")
                    @Min(value = 1, message = "A practice lasts at least 1 minute.")
                    @Max(value = 600, message = "A practice lasts at most 600 minutes.")
                    Integer durationMinutes,
            @Size(max = 120, message = "Keep the location under 120 characters.") String location,
            @Size(max = 5000, message = "Keep the plan under 5,000 characters.") String plan) {
        PracticeInput {
            title = title == null ? null : title.strip();
            location = location == null ? "" : location.strip();
            plan = plan == null ? "" : plan.strip();
        }
    }

    private static final String SELECT_PRACTICE = """
            select p.id, p.group_id, g.name as group_name, p.title, p.practice_date, p.start_time,
                   p.duration_minutes, p.location, p.plan
            from practice p
            join training_group g on g.id = p.group_id
            """;

    private final JdbcClient db;

    PracticeController(JdbcClient db) {
        this.db = db;
    }

    /** Coaches get every group's practices. Swimmers get their own group's. */
    @GetMapping
    List<Practice> list(
            @RequestParam LocalDate from, @RequestParam LocalDate to, @AuthenticationPrincipal ClubUser user) {
        return db.sql(SELECT_PRACTICE + """
                where p.practice_date between :from and :to
                  and (:everyGroup or p.group_id = (select s.group_id from swimmer s where s.id = :swimmerId))
                order by p.practice_date, p.start_time, g.name
                """)
                .param("from", from)
                .param("to", to)
                .param("everyGroup", user.role() == Role.COACH)
                .param("swimmerId", user.swimmerId(), java.sql.Types.BIGINT)
                .query(Practice.class)
                .list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Practice create(@Valid @RequestBody PracticeInput input) {
        try {
            long id = bind(db.sql("""
                    insert into practice (group_id, title, practice_date, start_time, duration_minutes, location, plan)
                    values (:groupId, :title, :date, :start, :minutes, :location, :plan)
                    returning id
                    """), input).query(Long.class).single();
            return find(id);
        } catch (DataIntegrityViolationException e) {
            throw new InvalidInputException("That group no longer exists.");
        }
    }

    @PutMapping("/{id}")
    Practice update(@PathVariable long id, @Valid @RequestBody PracticeInput input) {
        try {
            bind(db.sql("""
                    update practice
                    set group_id = :groupId, title = :title, practice_date = :date, start_time = :start,
                        duration_minutes = :minutes, location = :location, plan = :plan
                    where id = :id
                    """), input).param("id", id).update();
            return find(id);
        } catch (DataIntegrityViolationException e) {
            throw new InvalidInputException("That group no longer exists.");
        }
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        if (db.sql("delete from practice where id = :id").param("id", id).update() == 0) {
            throw new NotFoundException("Practice");
        }
    }

    private Practice find(long id) {
        return db.sql(SELECT_PRACTICE + "where p.id = :id")
                .param("id", id)
                .query(Practice.class)
                .optional()
                .orElseThrow(() -> new NotFoundException("Practice"));
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec sql, PracticeInput input) {
        return sql.param("groupId", input.groupId())
                .param("title", input.title())
                .param("date", input.practiceDate())
                .param("start", input.startTime())
                .param("minutes", input.durationMinutes())
                .param("location", input.location())
                .param("plan", input.plan());
    }
}
