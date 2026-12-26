package app.swimclub.auth;

import app.swimclub.web.InvalidInputException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    record LoginRequest(
            @NotNull(message = "Enter your username.") String username,
            @NotNull(message = "Enter your password.") String password) {}

    // BCrypt reads at most 72 bytes, so longer passwords are refused rather than silently cut.
    record PasswordChange(
            @NotNull(message = "Enter your current password.") String currentPassword,
            @NotNull(message = "Enter a new password.")
                    @Size(min = 10, max = 64, message = "Use a new password of 10 to 64 characters.")
                    String newPassword) {}

    record Me(String username, String displayName, Role role, Long swimmerId, boolean mustChangePassword) {
        static Me of(ClubUser u) {
            return new Me(u.username(), u.displayName(), u.role(), u.swimmerId(), u.mustChangePassword());
        }
    }

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final LoginThrottle throttle;
    private final Sessions sessions;
    private final String unusableHash;

    AuthController(UserRepository users, PasswordEncoder passwords, LoginThrottle throttle, Sessions sessions) {
        this.users = users;
        this.passwords = passwords;
        this.throttle = throttle;
        this.sessions = sessions;
        this.unusableHash = passwords.encode("no account has this password");
    }

    @GetMapping("/me")
    ResponseEntity<Me> me(@AuthenticationPrincipal ClubUser user) {
        return user == null
                ? ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()
                : ResponseEntity.ok(Me.of(user));
    }

    @PostMapping("/login")
    ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest login, HttpServletRequest request, HttpServletResponse response) {
        String username = login.username().strip();
        String address = request.getRemoteAddr();
        if (throttle.isBlocked(username, address)) {
            return problem(HttpStatus.TOO_MANY_REQUESTS, "Too many failed attempts. Try again in 15 minutes.");
        }
        Optional<ClubUser> user = users.findByUsername(username);
        // Always check a hash, so response time does not reveal which usernames exist.
        String hash = user.map(u -> users.passwordHash(u.id())).orElse(unusableHash);
        if (!passwords.matches(login.password(), hash) || user.isEmpty()) {
            throttle.failed(username, address);
            return problem(HttpStatus.UNAUTHORIZED, "That username and password don't match.");
        }
        throttle.succeeded(username, address);
        sessions.start(user.get(), request, response);
        return ResponseEntity.ok(Me.of(user.get()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, null);
    }

    @PostMapping("/password")
    Me changePassword(
            @AuthenticationPrincipal ClubUser user,
            @Valid @RequestBody PasswordChange change,
            HttpServletRequest request,
            HttpServletResponse response) {
        if (!passwords.matches(change.currentPassword(), users.passwordHash(user.id()))) {
            throw new InvalidInputException("Your current password is not right.");
        }
        if (change.newPassword().equals(change.currentPassword())) {
            throw new InvalidInputException("Choose a password you haven't been using.");
        }
        users.changePassword(user.id(), passwords.encode(change.newPassword()), false);
        // Other sessions now hold an old version and are signed out; this one carries on.
        ClubUser updated = users.findById(user.id()).orElseThrow();
        sessions.start(updated, request, response);
        return Me.of(updated);
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail) {
        return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status, detail));
    }
}
