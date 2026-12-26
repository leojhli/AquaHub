package app.aquahub.auth;

import app.aquahub.activity.Logged;
import app.aquahub.auth.IssuedLogins.IssuedLogin;
import app.aquahub.web.ConflictException;
import app.aquahub.web.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coaches")
class CoachController {
    record Coach(long id, String displayName, String username, boolean you) {}

    record CoachInput(
            @NotBlank(message = "Enter the coach's name.")
                    @Size(max = 80, message = "Keep the name under 80 characters.")
                    String displayName,
            @Username String username) {}

    private final UserRepository users;
    private final IssuedLogins logins;

    CoachController(UserRepository users, IssuedLogins logins) {
        this.users = users;
        this.logins = logins;
    }

    @GetMapping
    List<Coach> list(@AuthenticationPrincipal ClubUser me) {
        return users.coaches().stream()
                .map(c -> new Coach(c.id(), c.displayName(), c.username(), c.id() == me.id()))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Logged("Added a coach")
    IssuedLogin add(@Valid @RequestBody CoachInput input) {
        return logins.forNewCoach(input.username(), input.displayName().strip());
    }

    @PostMapping("/{id}/password")
    @Logged("Reset a coach's password")
    IssuedLogin resetPassword(@PathVariable long id, @AuthenticationPrincipal ClubUser me) {
        if (id == me.id()) {
            throw new ConflictException("Change your own password from your name at the top of the page.");
        }
        return logins.reset(coach(id));
    }

    /** Nobody can remove themselves, so the club always keeps at least one coach. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Logged("Removed a coach")
    void remove(@PathVariable long id, @AuthenticationPrincipal ClubUser me) {
        if (id == me.id()) {
            throw new ConflictException("You can't remove yourself. Ask another coach to do it.");
        }
        users.delete(coach(id).id());
    }

    private ClubUser coach(long id) {
        return users.findById(id)
                .filter(u -> u.role() == Role.COACH)
                .orElseThrow(() -> new NotFoundException("Coach"));
    }
}
