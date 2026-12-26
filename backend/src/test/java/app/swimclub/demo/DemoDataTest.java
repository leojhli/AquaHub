package app.swimclub.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import app.swimclub.ApiTest;
import app.swimclub.swimmers.SwimmerRepository;
import app.swimclub.times.TimeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DemoDataTest extends ApiTest {
    @Autowired SwimmerRepository swimmers;
    @Autowired TimeRepository times;

    @Test
    void fillsAnEmptyDatabaseOnceAndLeavesAUsedOneAlone() {
        DemoData demo = new DemoData(db, users, swimmers, times, passwords);
        demo.run(null);
        assertEquals(0, swimmers.list().size(), "a coach already exists, so nothing is added");

        db.sql("delete from app_user").update();
        demo.run(null);
        assertEquals(24, swimmers.list().size());
        assertTrue(db.sql("select count(*) from swim_time").query(Integer.class).single() > 1500);
    }
}
