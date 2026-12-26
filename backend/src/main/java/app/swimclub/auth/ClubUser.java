package app.swimclub.auth;

import java.io.Serializable;

/** The signed-in person. {@code swimmerId} is set for swimmers only. */
public record ClubUser(
        long id,
        String username,
        String displayName,
        Role role,
        Long swimmerId,
        boolean mustChangePassword,
        int credentialsVersion)
        implements Serializable {

    /** Coaches may see every swimmer; swimmers may see only themselves. */
    public boolean maySee(long otherSwimmerId) {
        return role == Role.COACH || (swimmerId != null && swimmerId == otherSwimmerId);
    }

    /** Someone holding a temporary password can do nothing until they choose their own. */
    String authority() {
        return mustChangePassword ? "ROLE_PENDING" : "ROLE_" + role;
    }
}
