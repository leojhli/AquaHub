package app.aquahub.auth;

import app.aquahub.web.ConflictException;
import app.aquahub.web.NotFoundException;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {
    private static final String SELECT_USER = """
            select id, username, display_name, role, swimmer_id, must_change_password, credentials_version
            from app_user
            """;

    private final JdbcClient db;

    UserRepository(JdbcClient db) {
        this.db = db;
    }

    public Optional<ClubUser> findById(long id) {
        return db.sql(SELECT_USER + "where id = :id").param("id", id).query(ClubUser.class).optional();
    }

    Optional<ClubUser> findByUsername(String username) {
        return db.sql(SELECT_USER + "where lower(username) = lower(:username)")
                .param("username", username)
                .query(ClubUser.class)
                .optional();
    }

    Optional<ClubUser> findBySwimmer(long swimmerId) {
        return db.sql(SELECT_USER + "where swimmer_id = :swimmerId")
                .param("swimmerId", swimmerId)
                .query(ClubUser.class)
                .optional();
    }

    String passwordHash(long userId) {
        return db.sql("select password_hash from app_user where id = :id")
                .param("id", userId)
                .query(String.class)
                .single();
    }

    public boolean anyCoachExists() {
        return db.sql("select exists (select 1 from app_user where role = 'COACH')")
                .query(Boolean.class)
                .single();
    }

    List<ClubUser> coaches() {
        return db.sql(SELECT_USER + "where role = 'COACH' order by display_name, id").query(ClubUser.class).list();
    }

    void deleteBySwimmer(long swimmerId) {
        db.sql("delete from app_user where swimmer_id = :id").param("id", swimmerId).update();
    }

    void deleteCoach(long id) {
        if (db.sql("delete from app_user where id = :id and role = 'COACH'").param("id", id).update() == 0) {
            throw new NotFoundException("Coach");
        }
    }

    public void createCoach(String username, String passwordHash, String displayName, boolean mustChangePassword) {
        try {
            db.sql("""
                    insert into app_user (username, password_hash, role, display_name, must_change_password)
                    values (:username, :hash, 'COACH', :name, :mustChange)
                    """)
                    .param("username", username)
                    .param("hash", passwordHash)
                    .param("name", displayName)
                    .param("mustChange", mustChangePassword)
                    .update();
        } catch (DuplicateKeyException e) {
            throw usernameTaken(username);
        }
    }

    public void createSwimmerLogin(
            long swimmerId, String username, String passwordHash, String displayName, boolean mustChangePassword) {
        try {
            db.sql("""
                    insert into app_user (username, password_hash, role, display_name, swimmer_id, must_change_password)
                    values (:username, :hash, 'SWIMMER', :name, :swimmerId, :mustChange)
                    """)
                    .param("username", username)
                    .param("hash", passwordHash)
                    .param("name", displayName)
                    .param("swimmerId", swimmerId)
                    .param("mustChange", mustChangePassword)
                    .update();
        } catch (DuplicateKeyException e) {
            throw usernameTaken(username);
        }
    }

    /** For the demo, whose passwords are public. */
    public void fixPasswords() {
        db.sql("update app_user set fixed_password = true").update();
    }

    void changePassword(long userId, String passwordHash, boolean mustChangePassword) {
        int changed = db.sql("""
                update app_user
                set password_hash = :hash, must_change_password = :mustChange,
                    credentials_version = credentials_version + 1
                where id = :id and not fixed_password
                """)
                .param("hash", passwordHash)
                .param("mustChange", mustChangePassword)
                .param("id", userId)
                .update();
        if (changed == 0) {
            throw new ConflictException("The demo's own passwords can't be changed.");
        }
    }

    private static ConflictException usernameTaken(String username) {
        return new ConflictException("The username " + username + " is already taken.");
    }
}
