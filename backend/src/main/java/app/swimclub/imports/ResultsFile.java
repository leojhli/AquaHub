package app.swimclub.imports;

import app.swimclub.swimmers.Swimmer;
import app.swimclub.times.Event;
import app.swimclub.times.Event.Course;
import app.swimclub.times.Event.Stroke;
import app.swimclub.times.SwimClock;
import app.swimclub.web.InvalidInputException;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/** Reads a CSV of meet results and matches each row to a swimmer and an event. */
class ResultsFile {
    static final int MAX_ROWS = 5000;
    private static final List<String> REQUIRED =
            List.of("firstname", "lastname", "date", "distance", "stroke", "course", "time");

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
        CSVFormat format = CSVFormat.DEFAULT.builder().setTrim(true).setIgnoreEmptyLines(true).get();
        try (CSVParser parser = format.parse(new StringReader(decode(file)))) {
            Map<String, Integer> columns = null;
            List<Row> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                if (columns == null) {
                    columns = columns(record);
                } else if (record.stream().anyMatch(cell -> !cell.isEmpty())) {
                    if (rows.size() == MAX_ROWS) {
                        throw new InvalidInputException(
                                "The file has more than " + MAX_ROWS + " rows. Split it into smaller files.");
                    }
                    rows.add(row(record, columns, record.getRecordNumber()));
                }
            }
            if (rows.isEmpty()) {
                throw new InvalidInputException("The file has no results in it.");
            }
            return rows;
        } catch (IOException | UncheckedIOException | IllegalStateException e) {
            throw new InvalidInputException("This doesn't look like a CSV file. Check for an unclosed quote mark.");
        }
    }

    private static Map<String, Integer> columns(CSVRecord header) {
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            columns.putIfAbsent(simplify(header.get(i)), i);
        }
        List<String> missing = REQUIRED.stream().filter(name -> !columns.containsKey(name)).toList();
        if (!missing.isEmpty()) {
            throw new InvalidInputException("The first row must name the columns. Missing: "
                    + String.join(", ", missing).replace("firstname", "first name").replace("lastname", "last name")
                    + ".");
        }
        return columns;
    }

    private Row row(CSVRecord record, Map<String, Integer> columns, long line) {
        String first = cell(record, columns, "firstname");
        String last = cell(record, columns, "lastname");
        String name = (first + " " + last).strip();
        try {
            Swimmer swimmer = swimmer(first, last, cell(record, columns, "birthyear"));
            Event event = event(
                    cell(record, columns, "distance"), cell(record, columns, "stroke"), cell(record, columns, "course"));
            int cs = SwimClock.parse(cell(record, columns, "time"));
            SwimClock.checkPlausible(cs, event.distance());
            LocalDate date = date(cell(record, columns, "date"));
            String meet = cell(record, columns, "meet");
            if (meet.length() > 120) {
                throw new InvalidInputException("Keep the meet name under 120 characters.");
            }
            return new Row(line, name, new Swim(swimmer.id(), event, cs, date, meet), null);
        } catch (InvalidInputException e) {
            return new Row(line, name, null, e.getMessage());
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
        Stroke s = STROKES.get(simplify(stroke));
        if (s == null) {
            throw new InvalidInputException("Stroke must be Free, Back, Breast, Fly or IM.");
        }
        Course c = COURSES.get(simplify(course));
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

    private static String cell(CSVRecord record, Map<String, Integer> columns, String column) {
        Integer index = columns.get(column);
        return index == null || index >= record.size() ? "" : record.get(index);
    }

    /** Spreadsheets save CSV as UTF-8 or, on older Windows setups, as Windows-1252. */
    private static String decode(byte[] file) {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString();
        } catch (CharacterCodingException e) {
            text = new String(file, Charset.forName("windows-1252"));
        }
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    private static String nameKey(String first, String last) {
        return (first.strip() + " " + last.strip()).toLowerCase(Locale.ROOT);
    }

    private static String eventKey(int distance, Stroke stroke, Course course) {
        return distance + "" + stroke + course;
    }

    private static String simplify(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
