package app.aquahub.times;

import app.aquahub.activity.Logged;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Downloads every time as a CSV file with the same columns that the import reads. */
@RestController
class ExportController {
    private final JdbcClient db;

    ExportController(JdbcClient db) {
        this.db = db;
    }

    @GetMapping("/api/times.csv")
    @Logged("Downloaded every swimmer's times")
    ResponseEntity<byte[]> download() {
        // The mark at the start makes Excel read accented names correctly.
        StringBuilder text = new StringBuilder("\uFEFF");
        try (CSVPrinter csv = new CSVPrinter(text, CSVFormat.DEFAULT)) {
            csv.printRecord(
                    "First name", "Last name", "Birth year", "Date", "Distance", "Stroke", "Course", "Time", "Meet");
            db.sql("""
                    select s.first_name, s.last_name, s.birth_year, t.swum_on, e.distance, e.stroke, e.course,
                           t.time_cs, t.meet
                    from swim_time t
                    join swimmer s on s.id = t.swimmer_id
                    join event e on e.id = t.event_id
                    order by s.last_name, s.first_name, s.id, t.swum_on, t.id
                    """)
                    .query(row -> {
                        try {
                            csv.printRecord(
                                    notAFormula(row.getString("first_name")),
                                    notAFormula(row.getString("last_name")),
                                    row.getInt("birth_year"),
                                    row.getString("swum_on"),
                                    row.getInt("distance"),
                                    row.getString("stroke"),
                                    row.getString("course"),
                                    SwimClock.format(row.getInt("time_cs")),
                                    notAFormula(row.getString("meet")));
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("aquahub-times.csv").build().toString())
                .body(text.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Spreadsheets run a cell that starts with one of these as a formula, so typed text gets a quote first. */
    private static String notAFormula(String text) {
        return !text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0 ? "'" + text : text;
    }
}
