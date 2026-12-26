package app.aquahub.swimmers;

import app.aquahub.activity.Logged;
import app.aquahub.web.CsvTable;
import app.aquahub.web.InvalidInputException;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Adds a whole club's swimmers from a CSV file. Groups named in the file are created if they're new. */
@RestController
@RequestMapping("/api/swimmers/import")
class RosterController {
    private static final List<String> REQUIRED = List.of("first name", "last name", "birth year");

    enum Status {
        OK,
        DUPLICATE,
        PROBLEM
    }

    record RowResult(long line, String swimmerName, String birthYear, String groupName, Status status, String problem) {}

    record Result(List<RowResult> rows) {}

    private final JdbcClient db;
    private final SwimmerRepository swimmers;

    RosterController(JdbcClient db, SwimmerRepository swimmers) {
        this.db = db;
        this.swimmers = swimmers;
    }

    @PostMapping("/check")
    Result check(@RequestParam MultipartFile file) throws IOException {
        return process(file.getBytes(), false);
    }

    @PostMapping
    @Transactional
    @Logged("Imported a list of swimmers")
    public Result save(@RequestParam MultipartFile file) throws IOException {
        return process(file.getBytes(), true);
    }

    private Result process(byte[] file, boolean save) {
        Set<String> known = new HashSet<>();
        swimmers.list().forEach(s -> known.add(key(s.firstName(), s.lastName(), s.birthYear())));
        List<RowResult> results = new ArrayList<>();
        for (CsvTable.Row row : CsvTable.read(file, REQUIRED)) {
            String first = row.get("first name");
            String last = row.get("last name");
            String group = row.get("group");
            String birthYear = row.get("birth year");
            Status status;
            String problem = null;
            try {
                SwimmerDetails details = details(first, last, birthYear, row);
                if (group.length() > 80) {
                    throw new InvalidInputException("Keep the group name under 80 characters.");
                }
                status = known.add(key(first, last, details.birthYear())) ? Status.OK : Status.DUPLICATE;
                if (save && status == Status.OK) {
                    swimmers.create(group.isEmpty() ? details : details.inGroup(findOrCreateGroup(group)));
                }
            } catch (InvalidInputException e) {
                status = Status.PROBLEM;
                problem = e.getMessage();
            }
            results.add(new RowResult(
                    row.line(), (first + " " + last).strip(), birthYear, group, status, problem));
        }
        return new Result(results);
    }

    private static SwimmerDetails details(String first, String last, String birthYear, CsvTable.Row row) {
        String consentBy = row.get("consent by");
        if (first.isEmpty() || last.isEmpty()) {
            throw new InvalidInputException("Enter a first and last name.");
        }
        if (first.length() > 80 || last.length() > 80 || consentBy.length() > 120) {
            throw new InvalidInputException("One of the names is too long.");
        }
        if (!birthYear.matches("\\d{4}")) {
            throw new InvalidInputException("Write the birth year with four digits, like 2012.");
        }
        SwimmerDetails details = new SwimmerDetails(
                first, last, Integer.valueOf(birthYear), null, consentDate(row.get("consent date")), consentBy, null);
        details.check();
        return details;
    }

    private static LocalDate consentDate(String text) {
        try {
            return text.isEmpty() ? null : LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("Write the consent date as YYYY-MM-DD, like 2026-03-14.");
        }
    }

    private long findOrCreateGroup(String name) {
        return db.sql("select id from training_group where lower(name) = lower(:name)")
                .param("name", name)
                .query(Long.class)
                .optional()
                .orElseGet(() -> db.sql("insert into training_group (name) values (:name) returning id")
                        .param("name", name)
                        .query(Long.class)
                        .single());
    }

    private static String key(String first, String last, int birthYear) {
        return (first + " " + last).toLowerCase(Locale.ROOT) + " " + birthYear;
    }
}
