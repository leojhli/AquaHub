package app.swimclub.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing. Failures are counted per username and address together, so a stranger
 * failing on someone's username does not lock that person out. Counts live in memory, which is enough
 * for one server.
 */
@Component
class LoginThrottle {
    static final int MAX_FAILURES = 10;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private record Failures(int count, Instant since) {}

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();
    private final Clock clock = Clock.systemUTC();

    boolean isBlocked(String username, String address) {
        Failures f = failures.get(key(username, address));
        return f != null && f.count >= MAX_FAILURES && !expired(f);
    }

    void failed(String username, String address) {
        failures.values().removeIf(this::expired);
        failures.merge(
                key(username, address),
                new Failures(1, clock.instant()),
                (old, first) -> new Failures(old.count + 1, old.since));
    }

    void succeeded(String username, String address) {
        failures.remove(key(username, address));
    }

    private boolean expired(Failures f) {
        return f.since.plus(WINDOW).isBefore(clock.instant());
    }

    private static String key(String username, String address) {
        return address + " " + username.toLowerCase(Locale.ROOT);
    }
}
