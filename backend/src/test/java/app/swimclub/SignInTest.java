package app.swimclub;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class SignInTest extends ApiTest {

    @Test
    void tellsTheCoachWhoTheyAre() throws Exception {
        get("/api/auth/me", coach).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("COACH"));
    }

    @Test
    void refusesAWrongPasswordAndAnUnknownNameInTheSameWay() throws Exception {
        for (String name : new String[] {"coach", "nobody"}) {
            post("/api/auth/login", null, login(name, "wrong-password"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("That username and password don't match."));
        }
    }

    @Test
    void blocksGuessingAfterTenFailures() throws Exception {
        for (int i = 0; i < 10; i++) {
            post("/api/auth/login", null, login("guessed", "wrong-password")).andExpect(status().isUnauthorized());
        }
        post("/api/auth/login", null, login("guessed", "wrong-password")).andExpect(status().isTooManyRequests());
    }

    @Test
    void refusesAChangeWithoutACsrfToken() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/groups")
                        .session(coach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Senior\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void signingOutEndsTheSession() throws Exception {
        post("/api/auth/logout", coach, null).andExpect(status().isNoContent());
        get("/api/auth/me", null).andExpect(status().isUnauthorized());
        assertTrue(coach.isInvalid());
    }

    @Test
    void aTemporaryPasswordOnlyAllowsChoosingANewOne() throws Exception {
        long id = createSwimmer("Ada", "Reef", null);
        String temporary =
                read(post("/api/swimmers/" + id + "/login", coach, "{\"username\": \"ada\"}"), "$.temporaryPassword");
        MockHttpSession ada = signIn("ada", temporary);
        get("/api/auth/me", ada).andExpect(jsonPath("$.mustChangePassword").value(true));
        get("/api/swimmers/" + id, ada).andExpect(status().isForbidden());

        post("/api/auth/password", ada, passwordChange(temporary, "short")).andExpect(status().isBadRequest());
        post("/api/auth/password", ada, passwordChange(temporary, PASSWORD)).andExpect(status().isOk());
        get("/api/swimmers/" + id, ada).andExpect(status().isOk());
    }

    @Test
    void resettingAPasswordSignsTheSwimmerOutEverywhere() throws Exception {
        long id = createSwimmer("Ada", "Reef", null);
        MockHttpSession ada = swimmerSession(id, "ada");
        get("/api/swimmers/" + id, ada).andExpect(status().isOk());

        post("/api/swimmers/" + id + "/login", coach, "{\"username\": \"ada\"}").andExpect(status().isOk());
        get("/api/swimmers/" + id, ada).andExpect(status().isUnauthorized());
        post("/api/auth/login", null, login("ada", PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void deletingASwimmerRemovesTheirTimesAndLogin() throws Exception {
        long id = createSwimmer("Ada", "Reef", null);
        addTime(id, eventId(50, "FREE", "SCM"), "31.20", "2026-01-10").andExpect(status().isCreated());
        MockHttpSession ada = swimmerSession(id, "ada");

        send(HttpMethod.DELETE, "/api/swimmers/" + id, coach, null).andExpect(status().isNoContent());
        get("/api/swimmers/" + id, ada).andExpect(status().isUnauthorized());
        assertEquals(
                0, db.sql("select count(*) from swim_time").query(Integer.class).single());
    }
}
