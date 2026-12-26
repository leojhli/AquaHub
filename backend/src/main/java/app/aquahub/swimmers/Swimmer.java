package app.aquahub.swimmers;

import java.time.LocalDate;

/**
 * {@code username} is null until a coach issues the swimmer a login. {@code consentOn} is null until
 * someone has agreed to the swimmer's data being kept, and {@code leftOn} is null while they're in the club.
 */
public record Swimmer(
        long id,
        String firstName,
        String lastName,
        int birthYear,
        Long groupId,
        String groupName,
        String username,
        LocalDate consentOn,
        String consentBy,
        LocalDate leftOn) {

    public String name() {
        return firstName + " " + lastName;
    }
}
