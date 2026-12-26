package app.aquahub.imports;

import app.aquahub.swimmers.Swimmer;
import app.aquahub.times.Event;
import app.aquahub.times.Event.Course;
import app.aquahub.times.Event.Stroke;
import app.aquahub.times.SwimClock;
import app.aquahub.web.CsvTable;
import app.aquahub.web.InvalidInputException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reads a CSV of meet results and matches each row to a swimmer and an event. */
class ResultsFile {
    private static final List<String> REQUIRED =
            List.of("first name", "last name", "date", "distance", "stroke", "course", "time");

    private static final Map<String, Stroke> STROKES = Map.ofEntries(
            Map.entry("free", Stroke.FREE),
            Map.entry("freestyle", Stroke.FREE),
            Map.entry("back", Stroke.BACK),
            Map.entry("backstroke", Stroke.BACK),
            Map.entry("breast", Stroke.BREAST),
            Map.entry("breaststroke", Stroke.BREAST),
            Map.entry("fly", Stroke.FLY),
            Map.entry("butterfly", Stroke.FLY),
            Map.entry("im", Stroke.IM),
            Map.entry("medley", Stroke.IM),
            Map.entry("individualmedley", Stroke.IM));

    private static final Map<String, Course> COURSES = Map.of(
            "scm", Course.SCM, "25m", Course.SCM, "lcm", Course.LCM, "50m", Course.LCM, "scy", Course.SCY, "25y",
            Course.SCY);

    /** A row holds either a matched swim or the problem that stopped it. {@code line} counts from the header. */
    record Row(long line, String swimmerName, Swim swim, String problem) {}

    record Swim(long swimmerId, Event event, int timeCs, LocalDate swumOn, String meet) {}

    private final Map<String, List<Swimmer>> swimmersByName = new HashMap<>();
    private final Map<String, Event> eventsByKey = new HashMap<>();

    ResultsFile(List<Swimmer> swimmers, List<Event> events) {
        for (Swimmer s : swimmers) {
            swimmersByName.computeIfAbsent(nameKey(s.firstName(), s.lastName()), k -> new ArrayList<>()).add(s);
        }
        for (Event e : events) {
            eventsByKey.put(eventKey(e.distance(), e.stroke(), e.course()), e);
        }
    }

    List<Row> read(byte[] file) {
        return CsvTable.read(file, REQUIRED).stream().map(this::row).toList();
    }

    private Row row(CsvTable.Row cells) {
        String first = cells.get("first name");
        String last = cells.get("last name");
        String name = (first + " " + last).strip();
        try {
            Swimmer swimmer = swimmer(first, last, cells.get("birth year"));
            Event event = event(cells.get("distance"), cells.get("stroke"), cells.get("course"));
            int cs = SwimClock.parse(cells.get("time"));
            SwimClock.checkPlausible(cs, event.distance());
            LocalDate date = date(cells.get("date"));
            String meet = cells.get("meet");
            if (meet.length() > 120) {
                throw new InvalidInputException("Keep the meet name under 120 characters.");
            }
            return new Row(cells.line(), name, new Swim(swimmer.id(), event, cs, date, meet), null);
        } catch (InvalidInputException e) {
            return new Row(cells.line(), name, null, e.getMessage());
        }
    }

    private Swimmer swimmer(String first, String last, String birthYear) {
        List<Swimmer> matches = swimmersByName.getOrDefault(nameKey(first, last), List.of());
        if (!birthYear.isEmpty()) {
            matches = matches.stream().filter(s -> birthYear.equals(String.valueOf(s.birthYear()))).toList();
        }
        if (matches.isEmpty()) {
            throw new InvalidInputException(birthYear.isEmpty()
                    ? "No swimmer has this name. Add them first, or check the spelling."
                    : "No swimmer has this name and birth year. Add them first, or check the row.");
        }
        if (matches.size() > 1) {
            throw new InvalidInputException("More than one swimmer has this name. Add a birth year column.");
        }
        return matches.getFirst();
    }

    private Event event(String distance, String stroke, String course) {
        Stroke s = STROKES.get(CsvTable.simplify(stroke));
        if (s == null) {
            throw new InvalidInputException("Stroke must be Free, Back, Breast, Fly or IM.");
        }
        Course c = COURSES.get(CsvTable.simplify(course));
        if (c == null) {
            throw new InvalidInputException("Course must be SCM (25 m), LCM (50 m) or SCY (25 yd).");
        }
        Event event = eventsByKey.get(distance + s + c);
        if (event == null) {
            throw new InvalidInputException(
                    "There is no " + distance + " " + stroke + " event in " + c + ".");
        }
        return event;
    }

    private static LocalDate date(String text) {
        try {
            LocalDate date = LocalDate.parse(text);
            if (date.isAfter(LocalDate.now().plusDays(1))) {
                throw new InvalidInputException("The date is in the future.");
            }
            return date;
        } catch (DateTimeParseException e) {
            // 03/04/2026 means March in some places and April in others, so only one form is accepted.
            throw new InvalidInputException("Write the date as YYYY-MM-DD, like 2026-03-14.");
        }
    }

    private static String nameKey(String first, String last) {
        return (first.strip() + " " + last.strip()).toLowerCase(Locale.ROOT);
    }

    private static String eventKey(int distance, Stroke stroke, Course course) {
        return distance + "" + stroke + course;
    }
}
