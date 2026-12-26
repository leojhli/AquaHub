package app.aquahub.swimmers;

import app.aquahub.activity.Logged;
import app.aquahub.auth.ClubUser;
import app.aquahub.auth.IssuedLogins;
import app.aquahub.auth.IssuedLogins.IssuedLogin;
import app.aquahub.auth.Username;
import app.aquahub.web.ConflictException;
import app.aquahub.web.NotFoundException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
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
    record LoginInput(@Username String username) {}

    private final SwimmerRepository swimmers;
    private final IssuedLogins logins;

    SwimmerController(SwimmerRepository swimmers, IssuedLogins logins) {
        this.swimmers = swimmers;
        this.logins = logins;
    }

    @GetMapping
    List<Swimmer> list() {
        return swimmers.list();
    }

    @GetMapping("/{id}")
    @Logged("Viewed a swimmer")
    Swimmer get(@PathVariable long id, @AuthenticationPrincipal ClubUser user) {
        if (!user.maySee(id)) {
            throw new NotFoundException("Swimmer");
        }
        return swimmers.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Logged("Added a swimmer")
    Swimmer create(@Valid @RequestBody SwimmerDetails details) {
        details.check();
        return swimmers.get(swimmers.create(details));
    }

    @PutMapping("/{id}")
    @Transactional
    @Logged("Changed a swimmer's details")
    public Swimmer update(@PathVariable long id, @Valid @RequestBody SwimmerDetails details) {
        details.check();
        swimmers.update(id, details);
        if (!details.mayHaveLogin()) {
            logins.removeForSwimmer(id);
        }
        return swimmers.get(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    @Logged("Deleted a swimmer")
    public void delete(@PathVariable long id) {
        logins.removeForSwimmer(id);
        swimmers.delete(id);
    }

    @PostMapping("/{id}/login")
    @Logged("Issued a swimmer's login")
    IssuedLogin issueLogin(@PathVariable long id, @Valid @RequestBody LoginInput input) {
        Swimmer swimmer = swimmers.get(id);
        if (swimmer.leftOn() != null) {
            throw new ConflictException("This swimmer has left the club.");
        }
        if (swimmer.consentOn() == null) {
            throw new ConflictException("Record consent under Edit before creating a login.");
        }
        return logins.forSwimmer(id, swimmer.name(), input.username());
    }
}
