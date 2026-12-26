package app.swimclub.swimmers;

/** {@code username} is null until a coach issues the swimmer a login. */
public record Swimmer(
        long id, String firstName, String lastName, int birthYear, Long groupId, String groupName, String username) {

    public String name() {
        return firstName + " " + lastName;
    }
}
