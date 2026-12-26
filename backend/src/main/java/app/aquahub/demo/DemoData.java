package app.aquahub.demo;

import app.aquahub.auth.UserRepository;
import app.aquahub.practices.PracticeInput;
import app.aquahub.practices.PracticeRepository;
import app.aquahub.practices.PracticeSets.Block;
import app.aquahub.practices.PracticeSets.Kind;
import app.aquahub.practices.PracticeSets.Line;
import app.aquahub.swimmers.SwimmerDetails;
import app.aquahub.swimmers.SwimmerRepository;
import app.aquahub.times.Event;
import app.aquahub.times.Event.Course;
import app.aquahub.times.Event.Stroke;
import app.aquahub.times.TimeRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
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

    private record DemoPractice(String title, List<Block> sets) {}

    private static final Block WARM_UP = new Block("Warm-up", 1, List.of(
            line(1, 400, null, Kind.SWIM, null, null, "Easy"), line(4, 50, Stroke.FREE, Kind.DRILL, 70, null, "")));
    private static final Block COOL_DOWN =
            new Block("Cool-down", 1, List.of(line(1, 200, null, Kind.SWIM, null, null, "Easy")));

    private static final List<DemoPractice> PRACTICES = List.of(
            new DemoPractice("Aerobic base", List.of(WARM_UP, new Block("Main set", 1, List.of(
                    line(8, 200, Stroke.FREE, Kind.SWIM, 200, 80, "Hold the same time on all eight"))), COOL_DOWN)),
            new DemoPractice("Sprint and starts", List.of(WARM_UP, new Block("Main set", 3, List.of(
                    line(4, 50, Stroke.FREE, Kind.SWIM, 75, 95, ""),
                    line(1, 100, null, Kind.SWIM, 150, null, "Easy"))), COOL_DOWN)),
            new DemoPractice("Stroke technique", List.of(WARM_UP, new Block("Main set", 2, List.of(
                    line(4, 100, Stroke.IM, Kind.SWIM, 120, 80, ""))), new Block("Kick", 1, List.of(
                    line(6, 50, null, Kind.KICK, 75, null, "With a board"))), COOL_DOWN)),
            new DemoPractice("Threshold set", List.of(WARM_UP, new Block("Main set", 3, List.of(
                    line(5, 100, Stroke.FREE, Kind.SWIM, 105, 88, "Last one of each round fast"))), COOL_DOWN)));

    /** A pace is a percentage of the swimmer's 200 speed for longer repeats, and their 100 speed for the rest. */
    private static Line line(
            int repeats, int distance, Stroke stroke, Kind kind, Integer sendOff, Integer pacePercent, String note) {
        Integer race = pacePercent == null ? null : distance >= 100 ? Integer.valueOf(200) : Integer.valueOf(100);
        return new Line(repeats, distance, stroke, kind, sendOff, race, pacePercent, note);
    }

    private final JdbcClient db;
    private final JdbcTemplate batches;
    private final UserRepository users;
    private final SwimmerRepository swimmers;
    private final TimeRepository times;
    private final PracticeRepository practices;
    private final PasswordEncoder passwords;

    DemoData(
            JdbcClient db,
            JdbcTemplate batches,
            UserRepository users,
            SwimmerRepository swimmers,
            TimeRepository times,
            PracticeRepository practices,
            PasswordEncoder passwords) {
        this.db = db;
        this.batches = batches;
        this.users = users;
        this.swimmers = swimmers;
        this.times = times;
        this.practices = practices;
        this.passwords = passwords;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        refresh();
    }

    /**
     * Starts the demo over once it is a day old. That clears whatever visitors typed and keeps its dates
     * current. A database the demo didn't create is left alone.
     */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void refresh() {
        if (isOldDemo()) {
            db.sql("""
                    truncate training_group, swimmer, app_user, practice, attendance, time_import, swim_time,
                             activity, demo_club
                    restart identity cascade
                    """).update();
        }
        if (!users.anyCoachExists()) {
            fill();
        }
    }

    private boolean isOldDemo() {
        return db.sql("select exists (select 1 from demo_club where created_at < now() - interval '1 day')")
                .query(Boolean.class)
                .single();
    }

    private void fill() {
        db.sql("insert into demo_club default values").update();
        Random random = new Random(2026);
        LocalDate today = LocalDate.now();
        String hash = passwords.encode(PASSWORD);
        users.createCoach(COACH, hash, "Coach Demo", false);

        boolean loginCreated = false;
        for (DemoGroup group : GROUPS) {
            long groupId = db.sql("insert into training_group (name, description) values (:n, :d) returning id")
                    .param("n", group.name)
                    .param("d", group.description)
                    .query(Long.class)
                    .single();
            for (String[] name : group.swimmers) {
                int birthYear = today.getYear() - group.birthYearsAgo - random.nextInt(2);
                long id = swimmers.create(new SwimmerDetails(
                        name[0], name[1], birthYear, groupId, today.minusYears(1), "Parent of " + name[0], null));
                addTimes(id, group.pace * (1 + random.nextDouble() * 0.12), today, random);
                if (!loginCreated) {
                    users.createSwimmerLogin(id, SWIMMER, hash, name[0] + " " + name[1], false);
                    loginCreated = true;
                }
            }
            addPractices(groupId, group, today, random);
        }
        users.fixPasswords();
        log.info("Created the demo club. Sign in as {} or {} with the password {}.", COACH, SWIMMER, PASSWORD);
    }

    private void addPractices(long groupId, DemoGroup group, LocalDate today, Random random) {
        LocalTime start = group.name.equals("Senior") ? LocalTime.of(5, 45) : LocalTime.of(17, 0);
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        for (int week = -2; week <= 3; week++) {
            for (int day : new int[] {0, 2, 4}) {
                DemoPractice practice = PRACTICES.get(random.nextInt(PRACTICES.size()));
                LocalDate date = monday.plusWeeks(week).plusDays(day);
                long id = practices.create(new PracticeInput(
                        groupId,
                        practice.title,
                        date,
                        start,
                        group.name.equals("Junior") ? 60 : 90,
                        "Main pool",
                        "",
                        Course.SCM,
                        practice.sets));
                if (date.isBefore(today)) {
                    addAttendance(id, groupId, random);
                }
            }
        }
    }

    private void addAttendance(long practiceId, long groupId, Random random) {
        List<Long> group = db.sql("select id from swimmer where group_id = :id order by id")
                .param("id", groupId)
                .query(Long.class)
                .list();
        batches.batchUpdate(
                "insert into attendance (practice_id, swimmer_id, present) values (?, ?, ?)",
                group.stream()
                        .map(swimmerId -> new Object[] {practiceId, swimmerId, random.nextInt(8) > 0})
                        .toList());
    }

    /** A year and a half of meets, about one every five weeks, with times that mostly come down. */
    private void addTimes(long swimmerId, double pace, LocalDate today, Random random) {
        List<Event> events = times.events();
        double improvement = 0.05 + random.nextDouble() * 0.06;
        int meets = 15;
        List<Object[]> rows = new ArrayList<>();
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
                rows.add(new Object[] {swimmerId, event.id(), (int) Math.round(seconds * 100), date, meetName});
            }
        }
        batches.batchUpdate(
                "insert into swim_time (swimmer_id, event_id, time_cs, swum_on, meet) values (?, ?, ?, ?, ?)", rows);
    }
}
