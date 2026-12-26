package app.swimclub.auth;

import java.security.SecureRandom;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Issues logins to swimmers, each with a temporary password they must replace. */
@Service
public class SwimmerLogins {
    // Leaves out characters that are easy to misread when copied from paper.
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final int LENGTH = 12;

    /** The password is shown to the coach once and stored only as a hash. */
    public record IssuedLogin(String username, String temporaryPassword) {}

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final SecureRandom random = new SecureRandom();

    SwimmerLogins(UserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    /** Creates the swimmer's login, or resets its password if there already is one. */
    public IssuedLogin issue(long swimmerId, String swimmerName, String username) {
        String password = temporaryPassword();
        String hash = passwords.encode(password);
        var existing = users.findBySwimmer(swimmerId);
        if (existing.isPresent()) {
            users.changePassword(existing.get().id(), hash, true);
            return new IssuedLogin(existing.get().username(), password);
        }
        users.createSwimmerLogin(swimmerId, username, hash, swimmerName, true);
        return new IssuedLogin(username, password);
    }

    private String temporaryPassword() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) {
            password.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return password.toString();
    }
}
