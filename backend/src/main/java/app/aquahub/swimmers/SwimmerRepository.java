package app.aquahub.swimmers;

import app.aquahub.web.InvalidInputException;
import app.aquahub.web.NotFoundException;
import java.sql.Types;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

@Repository
public class SwimmerRepository {
    private static final String SELECT_SWIMMER = """
            select s.id, s.first_name, s.last_name, s.birth_year, s.group_id, g.name as group_name, u.username,
                   s.consent_on, s.consent_by, s.left_on
            from swimmer s
            left join training_group g on g.id = s.group_id
            left join app_user u on u.swimmer_id = s.id
            """;

    private final JdbcClient db;

    SwimmerRepository(JdbcClient db) {
        this.db = db;
    }

    public List<Swimmer> list() {
        return db.sql(SELECT_SWIMMER + "order by s.last_name, s.first_name, s.id").query(Swimmer.class).list();
    }

    public Swimmer get(long id) {
        return db.sql(SELECT_SWIMMER + "where s.id = :id")
                .param("id", id)
                .query(Swimmer.class)
                .optional()
                .orElseThrow(() -> new NotFoundException("Swimmer"));
    }

    public long create(SwimmerDetails details) {
        try {
            return bind(db.sql("""
                    insert into swimmer (first_name, last_name, birth_year, group_id, consent_on, consent_by, left_on)
                    values (:firstName, :lastName, :birthYear, :groupId, :consentOn, :consentBy, :leftOn)
                    returning id
                    """), details).query(Long.class).single();
        } catch (DataIntegrityViolationException e) {
            throw noSuchGroup();
        }
    }

    void update(long id, SwimmerDetails details) {
        try {
            bind(db.sql("""
                    update swimmer
                    set first_name = :firstName, last_name = :lastName, birth_year = :birthYear, group_id = :groupId,
                        consent_on = :consentOn, consent_by = :consentBy, left_on = :leftOn
                    where id = :id
                    """), details).param("id", id).update();
        } catch (DataIntegrityViolationException e) {
            throw noSuchGroup();
        }
    }

    /** The database also deletes the swimmer's times and login. */
    void delete(long id) {
        if (db.sql("delete from swimmer where id = :id").param("id", id).update() == 0) {
            throw new NotFoundException("Swimmer");
        }
    }

    private static StatementSpec bind(StatementSpec sql, SwimmerDetails details) {
        return sql.param("firstName", details.firstName())
                .param("lastName", details.lastName())
                .param("birthYear", details.birthYear())
                .param("groupId", details.groupId(), Types.BIGINT)
                .param("consentOn", details.consentOn(), Types.DATE)
                .param("consentBy", details.consentBy())
                .param("leftOn", details.leftOn(), Types.DATE);
    }

    private static InvalidInputException noSuchGroup() {
        return new InvalidInputException("That group no longer exists.");
    }
}
