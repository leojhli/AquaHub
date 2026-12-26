package app.aquahub.swimmers;

import app.aquahub.activity.Logged;
import app.aquahub.auth.ClubUser;
import app.aquahub.times.SwimClock;
import app.aquahub.web.NotFoundException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Everything held about one swimmer, as a text file that a family can read. A new column or table about
 * swimmers belongs here too.
 */
@RestController
class PersonalDataController {
    private final JdbcClient db;
    private final SwimmerRepository swimmers;

    PersonalDataController(JdbcClient db, SwimmerRepository swimmers) {
        this.db = db;
        this.swimmers = swimmers;
    }

    @GetMapping("/api/swimmers/{id}/data")
    @Logged("Downloaded everything held about a swimmer")
    ResponseEntity<byte[]> download(@PathVariable long id, @AuthenticationPrincipal ClubUser user) {
        if (!user.maySee(id)) {
            throw new NotFoundException("Swimmer");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("aquahub-data.txt").build().toString())
                .body(write(swimmers.get(id)).getBytes(StandardCharsets.UTF_8));
    }

    private String write(Swimmer s) {
        StringBuilder text = new StringBuilder("Everything AquaHub holds about " + s.name() + "\n\n");
        text.append("Birth year: ").append(s.birthYear()).append('\n');
        text.append("Group: ").append(s.groupName() == null ? "none" : s.groupName()).append('\n');
        text.append("Username: ").append(s.username() == null ? "none" : s.username()).append('\n');
        text.append("Consent: ")
                .append(s.consentOn() == null ? "not recorded" : s.consentOn() + ", given by " + s.consentBy())
                .append('\n');
        if (s.leftOn() != null) {
            text.append("Left the club: ").append(s.leftOn()).append('\n');
        }

        text.append("\nTimes\n");
        db.sql("""
                select t.swum_on, e.distance, e.stroke, e.course, t.time_cs, t.meet
                from swim_time t
                join event e on e.id = t.event_id
                where t.swimmer_id = :id
                order by t.swum_on, t.id
                """)
                .param("id", s.id())
                .query(row -> {
                    text.append("%s  %d %s %s  %s  %s".formatted(
                                    row.getString("swum_on"),
                                    row.getInt("distance"),
                                    row.getString("stroke"),
                                    row.getString("course"),
                                    SwimClock.format(row.getInt("time_cs")),
                                    row.getString("meet"))
                            .stripTrailing());
                    text.append('\n');
                });

        text.append("\nPractice attendance\n");
        db.sql("""
                select p.practice_date, p.title, a.present
                from attendance a
                join practice p on p.id = a.practice_id
                where a.swimmer_id = :id
                order by p.practice_date, p.start_time
                """)
                .param("id", s.id())
                .query(row -> {
                    text.append("%s  %s  %s\n".formatted(
                            row.getString("practice_date"),
                            row.getBoolean("present") ? "present" : "absent",
                            row.getString("title")));
                });
        return text.toString();
    }
}
