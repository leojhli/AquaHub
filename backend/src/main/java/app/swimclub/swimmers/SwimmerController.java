package app.swimclub.swimmers;

import app.swimclub.auth.ClubUser;
import app.swimclub.auth.SwimmerLogins;
import app.swimclub.auth.SwimmerLogins.IssuedLogin;
import app.swimclub.web.InvalidInputException;
import app.swimclub.web.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Year;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/swimmers")
class SwimmerController {
    record SwimmerInput(
            @NotBlank(message = "Enter a first name.")
                    @Size(max = 80, message = "Keep the first name under 80 characters.")
                    String firstName,
            @NotBlank(message = "Enter a last name.")
                    @Size(max = 80, message = "Keep the last name under 80 characters.")
                    String lastName,
            @NotNull(message = "Enter a birth year.") Integer birthYear,
            Long groupId) {
        SwimmerInput {
            firstName = firstName == null ? null : firstName.strip();
            lastName = lastName == null ? null : lastName.strip();
        }

        void check() {
            int thisYear = Year.now().getValue();
            if (birthYear < 1900 || birthYear > thisYear) {
                throw new InvalidInputException("Enter a birth year between 1900 and " + thisYear + ".");
            }
        }
    }

    record LoginInput(
            @NotNull(message = "Enter a username.")
                    @Pattern(
                            regexp = "[A-Za-z0-9._-]{3,40}",
                            message = "Use 3 to 40 letters, numbers, dots, dashes or underscores for the username.")
                    String username) {}

    private final SwimmerRepository swimmers;
    private final SwimmerLogins logins;

    SwimmerController(SwimmerRepository swimmers, SwimmerLogins logins) {
        this.swimmers = swimmers;
        this.logins = logins;
    }

    @GetMapping
    List<Swimmer> list() {
        return swimmers.list();
    }

    @GetMapping("/{id}")
    Swimmer get(@PathVariable long id, @AuthenticationPrincipal ClubUser user) {
        if (!user.maySee(id)) {
            throw new NotFoundException("Swimmer");
        }
        return swimmers.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Swimmer create(@Valid @RequestBody SwimmerInput in) {
        in.check();
        return swimmers.get(swimmers.create(in.firstName(), in.lastName(), in.birthYear(), in.groupId()));
    }

    @PutMapping("/{id}")
    Swimmer update(@PathVariable long id, @Valid @RequestBody SwimmerInput in) {
        in.check();
        swimmers.update(id, in.firstName(), in.lastName(), in.birthYear(), in.groupId());
        return swimmers.get(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        swimmers.delete(id);
    }

    @PostMapping("/{id}/login")
    IssuedLogin issueLogin(@PathVariable long id, @Valid @RequestBody LoginInput input) {
        return logins.issue(id, swimmers.get(id).name(), input.username());
    }
}
