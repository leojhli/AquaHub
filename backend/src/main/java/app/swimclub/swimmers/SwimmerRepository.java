package app.swimclub.swimmers;

import app.swimclub.web.InvalidInputException;
import app.swimclub.web.NotFoundException;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class SwimmerRepository {
    private static final String SELECT_SWIMMER = """
            select s.id, s.first_name, s.last_name, s.birth_year, s.group_id, g.name as group_name, u.username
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

    public long create(String firstName, String lastName, int birthYear, Long groupId) {
        try {
            return db.sql("""
                    insert into swimmer (first_name, last_name, birth_year, group_id)
                    values (:firstName, :lastName, :birthYear, :groupId)
                    returning id
                    """)
                    .param("firstName", firstName)
                    .param("lastName", lastName)
                    .param("birthYear", birthYear)
                    .param("groupId", groupId)
                    .query(Long.class)
                    .single();
        } catch (DataIntegrityViolationException e) {
            throw noSuchGroup();
        }
    }

    void update(long id, String firstName, String lastName, int birthYear, Long groupId) {
        try {
            db.sql("""
                    update swimmer
                    set first_name = :firstName, last_name = :lastName, birth_year = :birthYear, group_id = :groupId
                    where id = :id
                    """)
                    .param("firstName", firstName)
                    .param("lastName", lastName)
                    .param("birthYear", birthYear)
                    .param("groupId", groupId)
                    .param("id", id)
                    .update();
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

    private static InvalidInputException noSuchGroup() {
        return new InvalidInputException("That group no longer exists.");
    }
}
