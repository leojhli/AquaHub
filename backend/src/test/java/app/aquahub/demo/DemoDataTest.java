package app.aquahub.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.aquahub.ApiTest;
import app.aquahub.practices.PracticeRepository;
import app.aquahub.swimmers.SwimmerRepository;
import app.aquahub.times.TimeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

class DemoDataTest extends ApiTest {
    @Autowired SwimmerRepository swimmers;
    @Autowired TimeRepository times;
    @Autowired PracticeRepository practices;
    @Autowired JdbcTemplate batches;

    private DemoData demo;

    @BeforeEach
    void setUp() {
        demo = new DemoData(db, batches, users, swimmers, times, practices, passwords);
    }

    @Test
    void neverTouchesARealClub() throws Exception {
        createSwimmer("Ada", "Reef", null);
        demo.refresh();
        assertEquals(1, swimmers.list().size());
    }

    @Test
    void fillsAnEmptyDatabaseAndStartsOverAfterADay() throws Exception {
        db.sql("delete from app_user").update();
        demo.refresh();
        assertEquals(24, swimmers.list().size());
        assertTrue(db.sql("select count(*) from swim_time").query(Integer.class).single() > 1500);

        var visitor = signIn(DemoData.COACH, DemoData.PASSWORD);
        post("/api/auth/password", visitor, passwordChange(DemoData.PASSWORD, PASSWORD))
                .andExpect(status().isConflict());
        send(HttpMethod.DELETE, "/api/swimmers/1", visitor, null).andExpect(status().isConflict());
        send(HttpMethod.DELETE, "/api/swimmers/2", visitor, null).andExpect(status().isNoContent());

        db.sql("delete from swimmer where id > 3").update();
        demo.refresh();
        assertEquals(2, swimmers.list().size(), "a demo younger than a day is left as it is");

        db.sql("update demo_club set created_at = now() - interval '25 hours'").update();
        demo.refresh();
        assertEquals(24, swimmers.list().size());
    }
}
