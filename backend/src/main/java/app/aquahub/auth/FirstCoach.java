package app.aquahub.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first coach from FIRST_COACH_USERNAME and FIRST_COACH_PASSWORD on a new database. */
@Component
@Profile("!demo")
class FirstCoach implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(FirstCoach.class);

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String username;
    private final String password;

    FirstCoach(
            UserRepository users,
            PasswordEncoder passwords,
            @Value("${club.first-coach.username}") String username,
            @Value("${club.first-coach.password}") String password) {
        this.users = users;
        this.passwords = passwords;
        this.username = username.strip();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.anyCoachExists()) {
            return;
        }
        if (username.isEmpty() || password.length() < 10) {
            log.warn("There is no coach yet. Set FIRST_COACH_USERNAME and FIRST_COACH_PASSWORD "
                    + "(10 characters or more) and restart.");
            return;
        }
        users.createCoach(username, passwords.encode(password), username, false);
        log.info("Created the first coach, {}.", username);
    }
}
