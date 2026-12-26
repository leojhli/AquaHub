package app.swimclub.demo;

import app.swimclub.auth.UserRepository;
import app.swimclub.swimmers.SwimmerRepository;
import app.swimclub.times.Event;
import app.swimclub.times.Event.Course;
import app.swimclub.times.Event.Stroke;
import app.swimclub.times.TimeRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills an empty database with a made-up club. Every name and time here is invented. The demo passwords
 * are public, so never turn the demo profile on for a database that holds real people.
 */
@Component
@Profile("demo")
class DemoData implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    static final String COACH = "coach";
    static final String SWIMMER = "swimmer";
    static final String PASSWORD = "demo-password";

    private record DemoGroup(String name, String description, int birthYearsAgo, double pace, String[][] swimmers) {}

    private record DemoEvent(int distance, Stroke stroke, double secondsAtFullPace) {}

    private static final List<DemoGroup> GROUPS = List.of(
            new DemoGroup("Senior", "Morning and evening, competing all season", 17, 1.14, new String[][] {
                {"Maren", "Oduya"}, {"Theo", "Lindqvist"}, {"Priya", "Castellan"}, {"Jonah", "Whitlock"},
                {"Ines", "Farrow"}, {"Kofi", "Brandt"}, {"Lena", "Moriyama"}, {"Dario", "Finch"}}),
            new DemoGroup("Intermediate", "Building distance and turns", 14, 1.32, new String[][] {
                {"Nadia", "Prewitt"}, {"Oscar", "Tamblyn"}, {"Yuki", "Aldana"}, {"Elliot", "Varga"},
                {"Samira", "Holt"}, {"Bram", "Okonjo"}, {"Chloe", "Dunmore"}, {"Rafael", "Skye"}}),
            new DemoGroup("Junior", "Learning all four strokes", 11, 1.62, new String[][] {
                {"Wren", "Abbasi"}, {"Milo", "Hartigan"}, {"Tessa", "Quill"}, {"Arun", "Pemberton"},
                {"Freya", "Nakata"}, {"Hugo", "Baptiste"}, {"Zoe", "Marlowe"}, {"Kai", "Ellery"}}));

    private static final List<DemoEvent> EVENTS = List.of(
            new DemoEvent(50, Stroke.FREE, 23.5),
            new DemoEvent(100, Stroke.FREE, 51.5),
            new DemoEvent(200, Stroke.FREE, 113),
            new DemoEvent(400, Stroke.FREE, 240),
            new DemoEvent(100, Stroke.BACK, 57),
            new DemoEvent(100, Stroke.BREAST, 64),
            new DemoEvent(100, Stroke.FLY, 56),
            new DemoEvent(200, Stroke.IM, 128));

    private static final String[][] PLANS = {
        {"Aerobic base", "Warm-up: 400 easy, 4x50 drill\nMain: 10x200 free on 3:15, hold steady\nCool-down: 200 easy"},
        {"Sprint and starts", "Warm-up: 300 easy, 4x25 build\nMain: 12x25 fast on 1:00, 6 dives from the blocks\nCool-down: 300 easy"},
        {"Stroke technique", "Warm-up: 300 choice\nMain: 8x100 IM order, drill then swim\nKick: 6x50 on 1:15\nCool-down: 200 easy"},
        {"Threshold set", "Warm-up: 400 easy\nMain: 3 rounds of 5x100 on 1:40, last one of each round fast\nCool-down: 200 back"}};

    private final JdbcClient db;
    private final UserRepository users;
    private final SwimmerRepository swimmers;
    private final TimeRepository times;
    private final PasswordEncoder passwords;

    DemoData(
            JdbcClient db,
            UserRepository users,
            SwimmerRepository swimmers,
            TimeRepository times,
            PasswordEncoder passwords) {
        this.db = db;
        this.users = users;
        this.swimmers = swimmers;
        this.times = times;
        this.passwords = passwords;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.anyCoachExists()) {
            return;
        }
        Random random = new Random(2026);
        LocalDate today = LocalDate.now();
        String hash = passwords.encode(PASSWORD);
        users.createCoach(COACH, hash, "Coach Demo");

        boolean loginCreated = false;
        for (DemoGroup group : GROUPS) {
            long groupId = db.sql("insert into training_group (name, description) values (:n, :d) returning id")
                    .param("n", group.name)
                    .param("d", group.description)
                    .query(Long.class)
                    .single();
            addPractices(groupId, group, today, random);
            for (String[] name : group.swimmers) {
                int birthYear = today.getYear() - group.birthYearsAgo - random.nextInt(2);
                long id = swimmers.create(name[0], name[1], birthYear, groupId);
                addTimes(id, group.pace * (1 + random.nextDouble() * 0.12), today, random);
                if (!loginCreated) {
                    users.createSwimmerLogin(id, SWIMMER, hash, name[0] + " " + name[1], false);
                    loginCreated = true;
                }
            }
        }
        log.info("Created the demo club. Sign in as {} or {} with the password {}.", COACH, SWIMMER, PASSWORD);
    }

    private void addPractices(long groupId, DemoGroup group, LocalDate today, Random random) {
        LocalTime start = group.name.equals("Senior") ? LocalTime.of(5, 45) : LocalTime.of(17, 0);
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        for (int week = -2; week <= 3; week++) {
            for (int day : new int[] {0, 2, 4}) {
                String[] plan = PLANS[random.nextInt(PLANS.length)];
                db.sql("""
                        insert into practice (group_id, title, practice_date, start_time, duration_minutes, location, plan)
                        values (:groupId, :title, :date, :start, :minutes, :location, :plan)
                        """)
                        .param("groupId", groupId)
                        .param("title", plan[0])
                        .param("date", monday.plusWeeks(week).plusDays(day))
                        .param("start", start)
                        .param("minutes", group.name.equals("Junior") ? 60 : 90)
                        .param("location", "Main pool")
                        .param("plan", plan[1])
                        .update();
            }
        }
    }

    /** A year and a half of meets, about one every five weeks, with times that mostly come down. */
    private void addTimes(long swimmerId, double pace, LocalDate today, Random random) {
        List<Event> events = times.events();
        double improvement = 0.05 + random.nextDouble() * 0.06;
        int meets = 15;
        for (int meet = 0; meet < meets; meet++) {
            LocalDate date = today.minusDays(6L + (meets - 1 - meet) * 36L);
            Course course = date.getMonthValue() >= 5 && date.getMonthValue() <= 8 ? Course.LCM : Course.SCM;
            String meetName = (course == Course.LCM ? "Long Course Invitational " : "Short Course Open ") + date.getYear();
            for (DemoEvent demo : EVENTS) {
                if (random.nextInt(3) == 0) {
                    continue;
                }
                double progress = 1 - improvement * meet / (meets - 1);
                double form = 1 + random.nextGaussian() * 0.009;
                double seconds = demo.secondsAtFullPace * pace * progress * form * (course == Course.LCM ? 1.025 : 1);
                Event event = events.stream()
                        .filter(e -> e.distance() == demo.distance && e.stroke() == demo.stroke && e.course() == course)
                        .findFirst()
                        .orElseThrow();
                times.add(swimmerId, event.id(), (int) Math.round(seconds * 100), date, meetName, null);
            }
        }
    }
}
