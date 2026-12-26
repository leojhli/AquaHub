package app.swimclub;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class ClubTest extends ApiTest {

    @Test
    void aGroupWithSwimmersCannotBeDeleted() throws Exception {
        long group = createGroup("Senior");
        long swimmer = createSwimmer("Ada", "Reef", group);
        send(HttpMethod.DELETE, "/api/groups/" + group, coach, null).andExpect(status().isConflict());

        send(HttpMethod.DELETE, "/api/swimmers/" + swimmer, coach, null).andExpect(status().isNoContent());
        send(HttpMethod.DELETE, "/api/groups/" + group, coach, null).andExpect(status().isNoContent());
    }

    @Test
    void groupNamesAreUniqueIgnoringCase() throws Exception {
        createGroup("Senior");
        post("/api/groups", coach, "{\"name\": \"senior\"}").andExpect(status().isConflict());
    }

    @Test
    void aSwimmerCanMoveBetweenGroups() throws Exception {
        long junior = createGroup("Junior");
        long senior = createGroup("Senior");
        long id = createSwimmer("Ada", "Reef", junior);
        String moved = "{\"firstName\": \"Ada\", \"lastName\": \"Reef\", \"birthYear\": 2010, \"groupId\": %d}"
                .formatted(senior);
        send(HttpMethod.PUT, "/api/swimmers/" + id, coach, moved)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupName").value("Senior"));
    }

    @Test
    void explainsWhatIsWrongWithASwimmer() throws Exception {
        post("/api/swimmers", coach, "{\"firstName\": \" \", \"lastName\": \"Reef\", \"birthYear\": 2010}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Enter a first name."));
        post("/api/swimmers", coach, "{\"firstName\": \"Ada\", \"lastName\": \"Reef\", \"birthYear\": 1066}")
                .andExpect(status().isBadRequest());
        post("/api/swimmers", coach,
                        "{\"firstName\": \"Ada\", \"lastName\": \"Reef\", \"birthYear\": 2010, \"groupId\": 99}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("That group no longer exists."));
    }

    @Test
    void aPracticeCanBeChangedAndDeleted() throws Exception {
        long group = createGroup("Senior");
        String json = """
                {"groupId": %d, "title": "%s", "practiceDate": "2026-01-12", "startTime": "05:45",
                 "durationMinutes": 90, "plan": "10x200 free"}
                """;
        Integer id = read(post("/api/practices", coach, json.formatted(group, "Base")), "$.id");
        send(HttpMethod.PUT, "/api/practices/" + id, coach, json.formatted(group, "Threshold"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Threshold"))
                .andExpect(jsonPath("$.startTime").value("05:45:00"));
        send(HttpMethod.DELETE, "/api/practices/" + id, coach, null).andExpect(status().isNoContent());
        send(HttpMethod.DELETE, "/api/practices/" + id, coach, null).andExpect(status().isNotFound());
    }
}
