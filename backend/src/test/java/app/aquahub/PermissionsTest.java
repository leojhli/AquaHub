package app.aquahub;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpSession;

class PermissionsTest extends ApiTest {
    private long senior;
    private long junior;
    private long adaId;
    private long benId;
    private MockHttpSession ada;

    @BeforeEach
    void twoSwimmersInDifferentGroups() throws Exception {
        senior = createGroup("Senior");
        junior = createGroup("Junior");
        adaId = createSwimmer("Ada", "Reef", senior);
        benId = createSwimmer("Ben", "Shore", junior);
        ada = swimmerSession(adaId, "ada");
    }

    @Test
    void aSwimmerSeesOnlyThemselves() throws Exception {
        for (String page : new String[] {"", "/times", "/bests", "/data", "/attendance?since=2026-01-01"}) {
            get("/api/swimmers/" + adaId + page, ada).andExpect(status().isOk());
            get("/api/swimmers/" + benId + page, ada).andExpect(status().isNotFound());
        }
    }

    @Test
    void aSwimmerSeesOnlyTheirGroupsPractices() throws Exception {
        for (long group : new long[] {senior, junior}) {
            post("/api/practices", coach, practice(group)).andExpect(status().isCreated());
        }
        get("/api/practices/1", ada).andExpect(status().isOk());
        get("/api/practices/2", ada).andExpect(status().isNotFound());
        String january = "/api/practices?from=2026-01-01&to=2026-01-31";
        get(january, coach).andExpect(jsonPath("$.length()").value(2));
        get(january, ada)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].groupName").value("Senior"));
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /api/swimmers",
        "GET, /api/groups",
        "GET, /api/imports",
        "GET, /api/recent-bests?since=2026-01-01",
        "GET, /api/coaches",
        "GET, /api/activity",
        "GET, /api/times.csv",
        "GET, /api/rankings?eventId=1",
        "GET, /api/groups/1/bests?course=SCM",
        "GET, /api/practices/1/attendance",
        "PUT, /api/practices/1/attendance",
        "POST, /api/practices/copy-week",
        "POST, /api/coaches",
        "POST, /api/coaches/1/password",
        "DELETE, /api/coaches/1",
        "POST, /api/swimmers/import",
        "POST, /api/groups",
        "POST, /api/swimmers",
        "PUT, /api/swimmers/1",
        "DELETE, /api/swimmers/1",
        "POST, /api/swimmers/1/login",
        "POST, /api/swimmers/1/times",
        "DELETE, /api/swimmers/1/times/1",
        "POST, /api/practices",
        "DELETE, /api/practices/1",
        "POST, /api/imports",
        "DELETE, /api/imports/1"
    })
    void aSwimmerCannotDoWhatACoachDoes(String method, String url) throws Exception {
        send(HttpMethod.valueOf(method), url, ada, "{}").andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/swimmers", "/api/swimmers/1", "/api/events", "/api/practices", "/api/groups"})
    void aVisitorSeesNothing(String url) throws Exception {
        get(url, null).andExpect(status().isUnauthorized());
    }

    private static String practice(long groupId) {
        return """
                {"groupId": %d, "title": "Threshold", "practiceDate": "2026-01-12",
                 "startTime": "05:45", "durationMinutes": 90, "course": "SCM"}
                """.formatted(groupId);
    }
}
