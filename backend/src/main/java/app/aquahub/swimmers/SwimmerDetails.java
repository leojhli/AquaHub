package app.aquahub.swimmers;

import app.aquahub.web.InvalidInputException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.Year;

/** What a coach fills in about a swimmer. */
public record SwimmerDetails(
        @NotBlank(message = "Enter a first name.")
                @Size(max = 80, message = "Keep the first name under 80 characters.")
                String firstName,
        @NotBlank(message = "Enter a last name.") @Size(max = 80, message = "Keep the last name under 80 characters.")
                String lastName,
        @NotNull(message = "Enter a birth year.") Integer birthYear,
        Long groupId,
        LocalDate consentOn,
        @Size(max = 120, message = "Keep the name of who gave consent under 120 characters.") String consentBy,
        LocalDate leftOn) {
    public SwimmerDetails {
        firstName = firstName == null ? null : firstName.strip();
        lastName = lastName == null ? null : lastName.strip();
        consentBy = consentBy == null ? "" : consentBy.strip();
        // Someone who has left trains with no group.
        groupId = leftOn == null ? groupId : null;
    }

    void check() {
        int thisYear = Year.now().getValue();
        if (birthYear < 1900 || birthYear > thisYear) {
            throw new InvalidInputException("Enter a birth year between 1900 and " + thisYear + ".");
        }
        if ((consentOn == null) != consentBy.isEmpty()) {
            throw new InvalidInputException("Consent needs both a date and who gave it.");
        }
        if (consentOn != null && consentOn.isAfter(LocalDate.now().plusDays(1))) {
            throw new InvalidInputException("The consent date is in the future.");
        }
    }

    SwimmerDetails inGroup(long newGroupId) {
        return new SwimmerDetails(firstName, lastName, birthYear, newGroupId, consentOn, consentBy, leftOn);
    }

    boolean mayHaveLogin() {
        return consentOn != null && leftOn == null;
    }
}
