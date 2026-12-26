package app.swimclub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class ImportTest extends ApiTest {
    private static final String HEADER = "First name,Last name,Date,Distance,Stroke,Course,Time,Meet\n";

    @Test
    void checkingSavesNothingAndSavingKeepsTheGoodRows() throws Exception {
        createSwimmer("Ada", "Reef", null);
        String csv = HEADER
                + "Ada,Reef,2026-03-14,100,Freestyle,SCM,1:02.45,Spring Open\n"
                + "ada,REEF,2026-03-14,50,fly,25m,33.1,Spring Open\n"
                + "Ada,Reef,2026-03-14,100,Freestyle,SCM,1:02.45,Spring Open\n"
                + "Nobody,Here,2026-03-14,100,Free,SCM,1:02.45,Spring Open\n"
                + "Ada,Reef,14/03/2026,100,Free,SCM,1:02.45,Spring Open\n"
                + "Ada,Reef,2026-03-14,75,Free,SCM,45.00,Spring Open\n";

        upload("/api/imports/check", coach, csv)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importId").isEmpty())
                .andExpect(jsonPath("$.rows[*].status")
                        .value(org.hamcrest.Matchers.contains(
                                "OK", "OK", "DUPLICATE", "PROBLEM", "PROBLEM", "PROBLEM")))
                .andExpect(jsonPath("$.rows[0].line").value(2))
                .andExpect(jsonPath("$.rows[1].time").value("33.10"))
                .andExpect(jsonPath("$.rows[4].problem").value("Write the date as YYYY-MM-DD, like 2026-03-14."));
        assertEquals(0, storedTimes());

        upload("/api/imports", coach, csv)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[2].status").value("DUPLICATE"));
        assertEquals(2, storedTimes());
        get("/api/imports", coach).andExpect(jsonPath("$[0].timeCount").value(2));
    }

    @Test
    void importingTheSameFileAgainAddsNothing() throws Exception {
        createSwimmer("Ada", "Reef", null);
        String csv = HEADER + "Ada,Reef,2026-03-14,100,Free,SCM,1:02.45,Spring Open\n";
        upload("/api/imports", coach, csv);
        upload("/api/imports", coach, csv).andExpect(jsonPath("$.importId").isEmpty());
        assertEquals(1, storedTimes());
        get("/api/imports", coach).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void undoingAnImportRemovesOnlyItsTimes() throws Exception {
        long ada = createSwimmer("Ada", "Reef", null);
        addTime(ada, eventId(50, "FREE", "SCM"), "31.20", "2026-01-10");
        Integer id = read(
                upload("/api/imports", coach, HEADER + "Ada,Reef,2026-03-14,100,Free,SCM,1:02.45,\n"), "$.importId");
        assertEquals(2, storedTimes());
        send(HttpMethod.DELETE, "/api/imports/" + id, coach, null).andExpect(status().isNoContent());
        assertEquals(1, storedTimes());
    }

    @Test
    void twoSwimmersWithOneNameNeedABirthYear() throws Exception {
        createSwimmer("Ada", "Reef", null);
        post("/api/swimmers", coach, "{\"firstName\": \"Ada\", \"lastName\": \"Reef\", \"birthYear\": 2013}");
        upload("/api/imports/check", coach, HEADER + "Ada,Reef,2026-03-14,100,Free,SCM,1:02.45,\n")
                .andExpect(jsonPath("$.rows[0].status").value("PROBLEM"));
        upload(
                        "/api/imports/check",
                        coach,
                        "first_name,last_name,birth_year,date,distance,stroke,course,time\n"
                                + "Ada,Reef,2013,2026-03-14,100,Free,SCM,1:02.45\n")
                .andExpect(jsonPath("$.rows[0].status").value("OK"));
    }

    @Test
    void explainsAFileItCannotRead() throws Exception {
        upload("/api/imports/check", coach, "First name,Last name,Time\nAda,Reef,1:02.45\n")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("The first row must name the columns. Missing: date, distance, stroke, course."));
        upload("/api/imports/check", coach, "").andExpect(status().isBadRequest());
        upload("/api/imports/check", coach, HEADER + "\"Ada,Reef\n").andExpect(status().isBadRequest());
    }

    private int storedTimes() {
        return db.sql("select count(*) from swim_time").query(Integer.class).single();
    }
}
