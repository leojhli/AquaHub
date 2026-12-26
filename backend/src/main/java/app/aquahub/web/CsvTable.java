package app.aquahub.web;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/** An uploaded CSV file whose first row names the columns, in any order and any capitalization. */
public final class CsvTable {
    private static final int MAX_ROWS = 5000;

    /** {@code line} counts from the header, which is line 1, to match what a spreadsheet shows. */
    public record Row(long line, Map<String, String> cells) {
        /** The cell under a column such as "First name", or an empty string. */
        public String get(String column) {
            return cells.getOrDefault(simplify(column), "");
        }
    }

    private CsvTable() {}

    public static List<Row> read(byte[] file, List<String> requiredColumns) {
        CSVFormat format = CSVFormat.DEFAULT.builder().setTrim(true).setIgnoreEmptyLines(true).get();
        try (CSVParser parser = format.parse(new StringReader(decode(file)))) {
            List<String> columns = null;
            List<Row> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                if (columns == null) {
                    columns = record.stream().map(CsvTable::simplify).toList();
                    checkColumns(columns, requiredColumns);
                } else if (record.stream().anyMatch(cell -> !cell.isEmpty())) {
                    if (rows.size() == MAX_ROWS) {
                        throw new InvalidInputException(
                                "The file has more than " + MAX_ROWS + " rows. Split it into smaller files.");
                    }
                    Map<String, String> cells = new HashMap<>();
                    for (int i = 0; i < Math.min(columns.size(), record.size()); i++) {
                        cells.putIfAbsent(columns.get(i), record.get(i));
                    }
                    rows.add(new Row(record.getRecordNumber(), cells));
                }
            }
            if (rows.isEmpty()) {
                throw new InvalidInputException("The file has no rows under the column names.");
            }
            return rows;
        } catch (IOException | UncheckedIOException | IllegalStateException e) {
            throw new InvalidInputException("This doesn't look like a CSV file. Check for an unclosed quote mark.");
        }
    }

    private static void checkColumns(List<String> columns, List<String> required) {
        List<String> missing =
                required.stream().filter(name -> !columns.contains(simplify(name))).toList();
        if (!missing.isEmpty()) {
            throw new InvalidInputException(
                    "The first row must name the columns. Missing: " + String.join(", ", missing) + ".");
        }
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

    public static String simplify(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
