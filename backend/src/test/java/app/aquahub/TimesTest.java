package app.aquahub;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class TimesTest extends ApiTest {

    @Test
    void picksThePersonalBestPerEvent() throws Exception {
        long ada = createSwimmer("Ada", "Reef", null);
        int free100 = eventId(100, "FREE", "SCM");
        int free100LongCourse = eventId(100, "FREE", "LCM");
        addTime(ada, free100, "1:05.10", "2026-01-10");
        addTime(ada, free100, "1:02.45", "2026-02-10");
        addTime(ada, free100, "1:03.00", "2026-03-10");
        addTime(ada, free100LongCourse, "1:06.20", "2026-05-10");

        get("/api/swimmers/" + ada + "/bests", coach)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].eventId").value(free100))
                .andExpect(jsonPath("$[0].timeCs").value(6245))
                .andExpect(jsonPath("$[0].swumOn").value("2026-02-10"))
                .andExpect(jsonPath("$[0].swims").value(3))
                .andExpect(jsonPath("$[0].firstCs").value(6510))
                .andExpect(jsonPath("$[1].timeCs").value(6620));
    }

    @Test
    void comparesEachSwimWithTheBestBeforeIt() throws Exception {
        long ada = createSwimmer("Ada", "Reef", null);
        int free100 = eventId(100, "FREE", "SCM");
        // Entered out of order, because results often arrive late.
        addTime(ada, free100, "1:03.00", "2026-03-10");
        addTime(ada, free100, "1:05.10", "2026-01-10");
        addTime(ada, free100, "1:02.45", "2026-02-10");

        get("/api/swimmers/" + ada + "/times", coach)
                .andExpect(jsonPath("$[0].swumOn").value("2026-03-10"))
                .andExpect(jsonPath("$[0].previousBestCs").value(6245))
                .andExpect(jsonPath("$[1].previousBestCs").value(6510))
                .andExpect(jsonPath("$[2].previousBestCs").isEmpty());
    }

    @Test
    void recentBestsLeaveOutFirstSwimsAndSlowerSwims() throws Exception {
        long ada = createSwimmer("Ada", "Reef", null);
        int free50 = eventId(50, "FREE", "SCM");
        addTime(ada, free50, "31.20", "2026-01-10");
        addTime(ada, free50, "30.05", "2026-02-10");
        addTime(ada, free50, "30.40", "2026-03-10");

        get("/api/recent-bests?since=2026-01-01", coach)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].swimmerName").value("Ada Reef"))
                .andExpect(jsonPath("$[0].timeCs").value(3005))
                .andExpect(jsonPath("$[0].previousBestCs").value(3120));
        get("/api/recent-bests?since=2026-02-11", coach).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void refusesTimesThatCannotBeRight() throws Exception {
        long ada = createSwimmer("Ada", "Reef", null);
        int free100 = eventId(100, "FREE", "SCM");
        addTime(ada, free100, "abc", "2026-01-10").andExpect(status().isBadRequest());
        addTime(ada, free100, "2.45", "2026-01-10").andExpect(status().isBadRequest());
        addTime(ada, free100, "1:02.45", LocalDate.now().plusDays(3).toString()).andExpect(status().isBadRequest());
        addTime(99, free100, "1:02.45", "2026-01-10").andExpect(status().isNotFound());
    }

    @Test
    void refusesTheSameSwimTwiceAndDeletesOnRequest() throws Exception {
        long ada = createSwimmer("Ada", "Reef", null);
        long ben = createSwimmer("Ben", "Shore", null);
        int free100 = eventId(100, "FREE", "SCM");
        addTime(ada, free100, "1:02.45", "2026-01-10").andExpect(status().isCreated());
        addTime(ada, free100, "1:02.45", "2026-01-10").andExpect(status().isConflict());

        Integer id = read(get("/api/swimmers/" + ada + "/times", coach), "$[0].id");
        send(HttpMethod.DELETE, "/api/swimmers/" + ben + "/times/" + id, coach, null).andExpect(status().isNotFound());
        send(HttpMethod.DELETE, "/api/swimmers/" + ada + "/times/" + id, coach, null).andExpect(status().isNoContent());
    }

    @Test
    void ranksAnEventByEachSwimmersBest() throws Exception {
        long group = createGroup("Senior");
        long ada = createSwimmer("Ada", "Reef", group);
        long ben = createSwimmer("Ben", "Shore", group);
        int free50 = eventId(50, "FREE", "SCM");
        addTime(ada, free50, "31.20", "2026-01-10");
        addTime(ada, free50, "30.05", "2026-02-10");
        addTime(ben, free50, "29.90", "2026-02-10");
        addTime(ben, eventId(50, "FREE", "LCM"), "30.90", "2026-05-10");

        get("/api/rankings?eventId=" + free50, coach)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].swimmerName").value("Ben Shore"))
                .andExpect(jsonPath("$[1].timeCs").value(3005));
        get("/api/groups/" + group + "/bests?course=SCM", coach)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].swimmerName").value("Ada Reef"))
                .andExpect(jsonPath("$[0].timeCs").value(3005));
    }

    @Test
    void anExportCanBeImportedAgain() throws Exception {
        long ada = createSwimmer("Ada", "=Reef", null);
        long ben = createSwimmer("Zoë", "Shore", null);
        addTime(ada, eventId(50, "FREE", "SCM"), "31.20", "2026-01-10");
        addTime(ben, eventId(100, "IM", "SCY"), "1:12.00", "2026-01-10");
        String csv = get("/api/times.csv", coach)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertTrue(csv.contains("'=Reef"), "a formula is made harmless");
        upload("/api/imports/check", coach, csv).andExpect(jsonPath("$.rows[1].status").value("DUPLICATE"));
    }

    @Test
    void aSwimmerCanDownloadEverythingHeldAboutThem() throws Exception {
        long id = createSwimmer("Ada", "Reef", null);
        addTime(id, eventId(50, "FREE", "SCM"), "31.20", "2026-01-10");
        String text = get("/api/swimmers/" + id + "/data", swimmerSession(id, "ada"))
                .andReturn()
                .getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        for (String held : new String[] {"Ada Reef", "2010", "ada", "given by A parent", "2026-01-10  50 FREE SCM  31.20"}) {
            org.junit.jupiter.api.Assertions.assertTrue(text.contains(held), held);
        }
    }
}
