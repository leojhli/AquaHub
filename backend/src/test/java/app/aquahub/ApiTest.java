package app.aquahub;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import app.aquahub.auth.UserRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Runs the whole app against a real PostgreSQL. Each test starts with one coach and nothing else. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class ApiTest {
    protected static final String PASSWORD = "correct-horse-battery";

    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    static {
        postgres.start();
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcClient db;
    @Autowired protected UserRepository users;
    @Autowired protected PasswordEncoder passwords;

    protected MockHttpSession coach;

    @BeforeEach
    void startWithOneCoach() throws Exception {
        db.sql("""
                truncate training_group, swimmer, app_user, practice, attendance, time_import, swim_time, activity,
                         demo_club
                restart identity cascade
                """).update();
        users.createCoach("coach", passwords.encode(PASSWORD), "Coach Test", false);
        coach = signIn("coach", PASSWORD);
    }

    protected MockHttpSession signIn(String username, String password) throws Exception {
        return (MockHttpSession) send(HttpMethod.POST, "/api/auth/login", null, login(username, password))
                .andReturn()
                .getRequest()
                .getSession();
    }

    /** Sends the token the way the browser does: once as a cookie and once as a header. */
    private static RequestPostProcessor csrf() {
        return request -> {
            request.setCookies(new Cookie("XSRF-TOKEN", "test-token"));
            request.addHeader("X-XSRF-TOKEN", "test-token");
            return request;
        };
    }

    protected static String login(String username, String password) {
        return "{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password);
    }

    protected ResultActions send(HttpMethod method, String url, MockHttpSession session, String json) throws Exception {
        var call = request(method, url).with(csrf());
        if (session != null) {
            call.session(session);
        }
        if (json != null) {
            call.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(call);
    }

    protected ResultActions get(String url, MockHttpSession session) throws Exception {
        return send(HttpMethod.GET, url, session, null);
    }

    protected ResultActions post(String url, MockHttpSession session, String json) throws Exception {
        return send(HttpMethod.POST, url, session, json);
    }

    protected ResultActions put(String url, MockHttpSession session, String json) throws Exception {
        return send(HttpMethod.PUT, url, session, json);
    }

    protected ResultActions upload(String url, MockHttpSession session, String csv) throws Exception {
        var file = new MockMultipartFile("file", "results.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        return mvc.perform(multipart(url).file(file).session(session).with(csrf()));
    }

    protected static <T> T read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    protected long createGroup(String name) throws Exception {
        return ((Number) read(post("/api/groups", coach, "{\"name\": \"%s\"}".formatted(name)), "$.id")).longValue();
    }

    protected long createSwimmer(String first, String last, Long groupId) throws Exception {
        String json = ("{\"firstName\": \"%s\", \"lastName\": \"%s\", \"birthYear\": 2010, \"groupId\": %s,"
                + " \"consentOn\": \"2026-01-01\", \"consentBy\": \"A parent\"}")
                .formatted(first, last, groupId);
        return ((Number) read(post("/api/swimmers", coach, json), "$.id")).longValue();
    }

    /** Signs a swimmer in for the first time and replaces their temporary password. */
    protected MockHttpSession swimmerSession(long swimmerId, String username) throws Exception {
        String temporary = read(
                post("/api/swimmers/" + swimmerId + "/login", coach, "{\"username\": \"%s\"}".formatted(username)),
                "$.temporaryPassword");
        MockHttpSession session = signIn(username, temporary);
        post("/api/auth/password", session, passwordChange(temporary, PASSWORD));
        return session;
    }

    protected static String passwordChange(String from, String to) {
        return "{\"currentPassword\": \"%s\", \"newPassword\": \"%s\"}".formatted(from, to);
    }

    protected int eventId(int distance, String stroke, String course) {
        return db.sql("select id from event where distance = ? and stroke = ? and course = ?")
                .params(distance, stroke, course)
                .query(Integer.class)
                .single();
    }

    protected ResultActions addTime(long swimmerId, int eventId, String time, String date) throws Exception {
        return post(
                "/api/swimmers/" + swimmerId + "/times",
                coach,
                "{\"eventId\": %d, \"time\": \"%s\", \"swumOn\": \"%s\"}".formatted(eventId, time, date));
    }
}
