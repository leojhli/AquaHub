package app.swimclub.imports;

import app.swimclub.imports.ResultsFile.Row;
import app.swimclub.imports.ResultsFile.Swim;
import app.swimclub.swimmers.SwimmerRepository;
import app.swimclub.times.SwimClock;
import app.swimclub.times.TimeRepository;
import app.swimclub.web.NotFoundException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ImportService {
    enum Status {
        /** Will be saved, or has been. */
        OK,
        /** Already stored, or repeated within the file. Skipped. */
        DUPLICATE,
        /** Can't be read or matched. Skipped. */
        PROBLEM
    }

    record RowResult(
            long line,
            String swimmerName,
            Integer eventId,
            String time,
            LocalDate swumOn,
            String meet,
            Status status,
            String problem) {}

    /** {@code importId} is null for a check, which saves nothing, and when there was nothing to save. */
    record Result(Long importId, List<RowResult> rows) {}

    record PastImport(long id, String fileName, Instant importedAt, String importedBy, int timeCount) {}

    private final JdbcClient db;
    private final SwimmerRepository swimmers;
    private final TimeRepository times;

    ImportService(JdbcClient db, SwimmerRepository swimmers, TimeRepository times) {
        this.db = db;
        this.swimmers = swimmers;
        this.times = times;
    }

    @Transactional(readOnly = true)
    Result check(byte[] file) {
        return process(file, null);
    }

    /** Saves the good rows and skips the rest. All of them are saved or, if anything fails, none are. */
    @Transactional
    Result save(byte[] file, String fileName, long userId) {
        long importId = db.sql("insert into time_import (file_name, imported_by) values (:name, :user) returning id")
                .param("name", fileName)
                .param("user", userId)
                .query(Long.class)
                .single();
        Result result = process(file, importId);
        if (result.rows().stream().noneMatch(r -> r.status() == Status.OK)) {
            undo(importId);
            return new Result(null, result.rows());
        }
        return result;
    }

    List<PastImport> list() {
        return db.sql("""
                select i.id, i.file_name, i.imported_at, u.display_name as imported_by,
                       (select count(*) from swim_time t where t.import_id = i.id) as time_count
                from time_import i
                left join app_user u on u.id = i.imported_by
                order by i.imported_at desc
                limit 50
                """).query(PastImport.class).list();
    }

    /** Deletes the import and, through the database, every time it added. */
    void undo(long importId) {
        if (db.sql("delete from time_import where id = :id").param("id", importId).update() == 0) {
            throw new NotFoundException("Import");
        }
    }

    private Result process(byte[] file, Long importId) {
        Set<Swim> seen = new HashSet<>();
        List<RowResult> results = new ArrayList<>();
        for (Row row : new ResultsFile(swimmers.list(), times.events()).read(file)) {
            Swim s = row.swim();
            if (s == null) {
                results.add(new RowResult(
                        row.line(), row.swimmerName(), null, null, null, null, Status.PROBLEM, row.problem()));
                continue;
            }
            boolean isNew = importId == null
                    ? seen.add(s) && !times.exists(s.swimmerId(), s.event().id(), s.timeCs(), s.swumOn(), s.meet())
                    : times.add(s.swimmerId(), s.event().id(), s.timeCs(), s.swumOn(), s.meet(), importId);
            results.add(new RowResult(
                    row.line(),
                    row.swimmerName(),
                    s.event().id(),
                    SwimClock.format(s.timeCs()),
                    s.swumOn(),
                    s.meet(),
                    isNew ? Status.OK : Status.DUPLICATE,
                    null));
        }
        return new Result(importId, results);
    }
}
