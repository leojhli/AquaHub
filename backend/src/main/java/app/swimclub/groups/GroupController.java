package app.swimclub.groups;

import app.swimclub.web.ConflictException;
import app.swimclub.web.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups")
class GroupController {
    record Group(long id, String name, String description, int swimmerCount) {}

    record GroupInput(
            @NotBlank(message = "Give the group a name.")
                    @Size(max = 80, message = "Keep the group name under 80 characters.")
                    String name,
            @Size(max = 500, message = "Keep the description under 500 characters.") String description) {
        GroupInput {
            name = name == null ? null : name.strip();
            description = description == null ? "" : description.strip();
        }
    }

    private static final String SELECT_GROUP = """
            select g.id, g.name, g.description,
                   (select count(*) from swimmer s where s.group_id = g.id) as swimmer_count
            from training_group g
            """;

    private final JdbcClient db;

    GroupController(JdbcClient db) {
        this.db = db;
    }

    @GetMapping
    List<Group> list() {
        return db.sql(SELECT_GROUP + "order by g.name").query(Group.class).list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Group create(@Valid @RequestBody GroupInput input) {
        try {
            long id = db.sql("insert into training_group (name, description) values (:name, :description) returning id")
                    .param("name", input.name())
                    .param("description", input.description())
                    .query(Long.class)
                    .single();
            return find(id);
        } catch (DuplicateKeyException e) {
            throw nameTaken(input);
        }
    }

    @PutMapping("/{id}")
    Group update(@PathVariable long id, @Valid @RequestBody GroupInput input) {
        try {
            db.sql("update training_group set name = :name, description = :description where id = :id")
                    .param("name", input.name())
                    .param("description", input.description())
                    .param("id", id)
                    .update();
            return find(id);
        } catch (DuplicateKeyException e) {
            throw nameTaken(input);
        }
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        try {
            if (db.sql("delete from training_group where id = :id").param("id", id).update() == 0) {
                throw new NotFoundException("Group");
            }
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(
                    "This group still has swimmers or practices. Move or delete them first.");
        }
    }

    private Group find(long id) {
        return db.sql(SELECT_GROUP + "where g.id = :id")
                .param("id", id)
                .query(Group.class)
                .optional()
                .orElseThrow(() -> new NotFoundException("Group"));
    }

    private static ConflictException nameTaken(GroupInput input) {
        return new ConflictException("There is already a group called " + input.name() + ".");
    }
}
