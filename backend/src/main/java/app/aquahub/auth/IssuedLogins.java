package app.aquahub.auth;

import java.security.SecureRandom;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Issues logins, each with a temporary password that its owner must replace. */
@Service
public class IssuedLogins {
    // Leaves out characters that are easy to misread when copied from paper.
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final int LENGTH = 12;

    /** The password is shown to the coach once and stored only as a hash. */
    public record IssuedLogin(String username, String temporaryPassword) {}

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final SecureRandom random = new SecureRandom();

    IssuedLogins(UserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    /** Creates the swimmer's login, or resets its password if there already is one. */
    public IssuedLogin forSwimmer(long swimmerId, String swimmerName, String username) {
        var existing = users.findBySwimmer(swimmerId);
        if (existing.isPresent()) {
            return reset(existing.get());
        }
        String password = temporaryPassword();
        users.createSwimmerLogin(swimmerId, username, passwords.encode(password), swimmerName, true);
        return new IssuedLogin(username, password);
    }

    IssuedLogin forNewCoach(String username, String displayName) {
        String password = temporaryPassword();
        users.createCoach(username, passwords.encode(password), displayName, true);
        return new IssuedLogin(username, password);
    }

    /** The new password also signs the person out everywhere. */
    IssuedLogin reset(ClubUser user) {
        String password = temporaryPassword();
        users.changePassword(user.id(), passwords.encode(password), true);
        return new IssuedLogin(user.username(), password);
    }

    public void removeForSwimmer(long swimmerId) {
        users.deleteBySwimmer(swimmerId);
    }

    private String temporaryPassword() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) {
            password.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return password.toString();
    }
}
