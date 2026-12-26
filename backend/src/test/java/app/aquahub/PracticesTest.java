package app.aquahub;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class PracticesTest extends ApiTest {
    private static final String SETS = """
            [{"name": "Warm-up", "rounds": 1, "lines": [{"repeats": 1, "distance": 400, "kind": "SWIM"}]},
             {"name": "Main set", "rounds": 3, "lines": [
                {"repeats": 4, "distance": 50, "stroke": "FREE", "kind": "SWIM", "sendOffSeconds": 60,
                 "paceDistance": 100, "pacePercent": 90},
                {"repeats": 1, "distance": 100, "kind": "KICK", "note": "Easy"}]}]
            """;

    private long group;

    @BeforeEach
    void aGroup() throws Exception {
        group = createGroup("Senior");
    }

    @Test
    void addsUpTheDistanceAcrossRounds() throws Exception {
        create("2026-01-12", SETS)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.distance").value(400 + 3 * (4 * 50 + 100)))
                .andExpect(jsonPath("$.sets[1].lines[0].pacePercent").value(90))
                .andExpect(jsonPath("$.sets[1].lines[1].stroke").isEmpty())
                .andExpect(jsonPath("$.startTime").value("05:45:00"));
    }

    @Test
    void refusesSetsThatMakeNoSense() throws Exception {
        create("2026-01-12", SETS.replace("\"rounds\": 3", "\"rounds\": 0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Rounds go from 1 to 50."));
        create("2026-01-12", SETS.replace("\"pacePercent\": 90", "\"note\": \"\""))
                .andExpect(jsonPath("$.detail").value("A pace needs both a race and a percentage."));
        create("2026-01-12", SETS.replace("\"stroke\": \"FREE\", ", "")).andExpect(status().isBadRequest());
        create("2026-01-12", SETS.replace("400", "5000").replace("\"rounds\": 1", "\"rounds\": 50"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void canBeChangedAndDeleted() throws Exception {
        create("2026-01-12", SETS);
        put("/api/practices/1", coach, practice("2026-01-13", "[]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.practiceDate").value("2026-01-13"))
                .andExpect(jsonPath("$.distance").value(0));
        send(HttpMethod.DELETE, "/api/practices/1", coach, null).andExpect(status().isNoContent());
        send(HttpMethod.DELETE, "/api/practices/1", coach, null).andExpect(status().isNotFound());
    }

    @Test
    void copyingAWeekTwiceAddsItOnce() throws Exception {
        create("2026-01-12", SETS);
        create("2026-01-18", SETS);
        create("2026-01-19", "[]");
        String copy = "{\"from\": \"2026-01-12\", \"to\": \"2026-01-19\"}";
        // The 12th's copy would land on the practice that is already there.
        post("/api/practices/copy-week", coach, copy).andExpect(jsonPath("$.added").value(1));
        post("/api/practices/copy-week", coach, copy).andExpect(jsonPath("$.added").value(0));
        get("/api/practices?from=2026-01-19&to=2026-01-25", coach)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].practiceDate").value("2026-01-25"))
                .andExpect(jsonPath("$[1].distance").value(1300));
        post("/api/practices/copy-week", coach, "{\"from\": \"2026-01-12\", \"to\": \"2026-01-12\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void remembersWhoWasThereAfterTheyChangeGroup() throws Exception {
        long ada = createSwimmer("Ada", "Reef", group);
        long ben = createSwimmer("Ben", "Shore", group);
        create("2026-01-12", SETS);
        String url = "/api/practices/1/attendance";
        get(url, coach).andExpect(jsonPath("$[0].present").isEmpty());

        put(url, coach, "{\"presentIds\": [%d]}".formatted(ada))
                .andExpect(jsonPath("$[0].present").value(true))
                .andExpect(jsonPath("$[1].present").value(false));

        db.sql("update swimmer set group_id = null where id = ?").param(ben).update();
        get(url, coach).andExpect(jsonPath("$.length()").value(2));
        get("/api/swimmers/" + ben + "/attendance?since=2026-01-01", coach)
                .andExpect(jsonPath("$.marked").value(1))
                .andExpect(jsonPath("$.present").value(0));
    }

    private org.springframework.test.web.servlet.ResultActions create(String date, String sets) throws Exception {
        return post("/api/practices", coach, practice(date, sets));
    }

    private String practice(String date, String sets) {
        return """
                {"groupId": %d, "title": "Threshold", "practiceDate": "%s", "startTime": "05:45",
                 "durationMinutes": 90, "course": "SCM", "sets": %s}
                """.formatted(group, date, sets);
    }
}
