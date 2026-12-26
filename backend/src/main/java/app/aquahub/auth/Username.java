package app.aquahub.auth;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** The rule for a new username. */
@NotNull
@Pattern(regexp = "[A-Za-z0-9._-]{3,40}")
@ReportAsSingleViolation
@Constraint(validatedBy = {})
@Retention(RetentionPolicy.RUNTIME)
public @interface Username {
    String message() default "Use 3 to 40 letters, numbers, dots, dashes or underscores for the username.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
