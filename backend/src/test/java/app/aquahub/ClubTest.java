package app.aquahub;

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
    void aLoginNeedsConsentAndLeavingRemovesIt() throws Exception {
        long group = createGroup("Senior");
        long id = createSwimmer("Ada", "Reef", group);
        String details = "{\"firstName\": \"Ada\", \"lastName\": \"Reef\", \"birthYear\": 2010, \"groupId\": 1%s}";
        String consent = ", \"consentOn\": \"2026-01-01\", \"consentBy\": \"Sam Reef\"";
        String url = "/api/swimmers/" + id;
        String login = "{\"username\": \"ada\"}";

        put(url, coach, details.formatted("")).andExpect(status().isOk());
        post(url + "/login", coach, login).andExpect(status().isConflict());
        put(url, coach, details.formatted(", \"consentOn\": \"2026-01-01\"")).andExpect(status().isBadRequest());

        put(url, coach, details.formatted(consent)).andExpect(status().isOk());
        post(url + "/login", coach, login).andExpect(status().isOk());

        put(url, coach, details.formatted(consent + ", \"leftOn\": \"2026-06-01\""))
                .andExpect(jsonPath("$.leftOn").value("2026-06-01"))
                .andExpect(jsonPath("$.groupName").isEmpty())
                .andExpect(jsonPath("$.username").isEmpty());
    }

    @Test
    void coachesAddResetAndRemoveEachOther() throws Exception {
        String input = "{\"displayName\": \"Sam Tide\", \"username\": \"sam\"}";
        String temporary = read(post("/api/coaches", coach, input), "$.temporaryPassword");
        post("/api/coaches", coach, input).andExpect(status().isConflict());
        var sam = signIn("sam", temporary);
        post("/api/auth/password", sam, passwordChange(temporary, PASSWORD)).andExpect(status().isOk());
        get("/api/coaches", sam)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].displayName").value("Sam Tide"))
                .andExpect(jsonPath("$[1].you").value(true));

        post("/api/coaches/1/password", sam, null).andExpect(status().isOk());
        get("/api/coaches", coach).andExpect(status().isUnauthorized());

        send(HttpMethod.DELETE, "/api/coaches/2", sam, null).andExpect(status().isConflict());
        send(HttpMethod.DELETE, "/api/coaches/1", sam, null).andExpect(status().isNoContent());
        send(HttpMethod.DELETE, "/api/coaches/1", sam, null).andExpect(status().isNotFound());
    }

    @Test
    void importsAListOfSwimmersAndTheirGroups() throws Exception {
        createSwimmer("Ada", "Reef", null);
        String csv = "First name,Last name,Birth year,Group,Consent date,Consent by\n"
                + "Ada,Reef,2010,Senior,,\n"
                + "Ben,Shore,2012,Senior,2026-01-05,Kim Shore\n"
                + "Cleo,Sand,12,Senior,,\n"
                + "Dan,Cove,2011,,2026-01-05,\n";
        upload("/api/swimmers/import/check", coach, csv)
                .andExpect(jsonPath("$.rows[*].status")
                        .value(org.hamcrest.Matchers.contains("DUPLICATE", "OK", "PROBLEM", "PROBLEM")));
        get("/api/swimmers", coach).andExpect(jsonPath("$.length()").value(1));

        upload("/api/swimmers/import", coach, csv).andExpect(status().isOk());
        get("/api/swimmers", coach)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].groupName").value("Senior"))
                .andExpect(jsonPath("$[1].consentBy").value("Kim Shore"));
    }

    @Test
    void theActivityLogNamesTheCoachAndOutlivesTheSwimmer() throws Exception {
        long id = createSwimmer("Ada", "Reef", null);
        get("/api/swimmers/" + id, coach);
        get("/api/activity", coach)
                .andExpect(jsonPath("$[0].action").value("Viewed a swimmer"))
                .andExpect(jsonPath("$[0].coach").value("Coach Test"))
                .andExpect(jsonPath("$[0].swimmerName").value("Ada Reef"));
        send(HttpMethod.DELETE, "/api/swimmers/" + id, coach, null);
        get("/api/activity", coach)
                .andExpect(jsonPath("$[0].action").value("Deleted a swimmer"))
                .andExpect(jsonPath("$[0].swimmerId").value(1))
                .andExpect(jsonPath("$[0].swimmerName").isEmpty());
    }
}
