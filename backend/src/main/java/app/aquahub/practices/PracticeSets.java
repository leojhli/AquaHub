package app.aquahub.practices;

import app.aquahub.times.Event.Course;
import app.aquahub.times.Event.Stroke;
import app.aquahub.web.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The building blocks of a practice, such as "Main set, 3 rounds: 4 x 50 fly on 1:00, 200 free easy". */
public final class PracticeSets {
    public enum Kind {
        SWIM,
        KICK,
        PULL,
        DRILL
    }

    public record Block(
            @NotNull(message = "Name each part of the practice.")
                    @Size(min = 1, max = 60, message = "Name each part of the practice in up to 60 characters.")
                    String name,
            @Min(value = 1, message = "Rounds go from 1 to 50.") @Max(value = 50, message = "Rounds go from 1 to 50.")
                    int rounds,
            @NotEmpty(message = "Add at least one swim to each part.")
                    @Size(max = 30, message = "A part has at most 30 lines.")
                    List<@NotNull @Valid Line> lines) {}

    /**
     * One line of a set. {@code stroke} is null for the swimmer's choice.
     *
     * <p>The target is a share of race speed: 90% of the swimmer's 200 pace, say. It names the race
     * distance only, because the stroke comes from the line and the course from the practice.
     */
    public record Line(
            @Min(value = 1, message = "Repeats go from 1 to 100.") @Max(value = 100, message = "Repeats go from 1 to 100.")
                    int repeats,
            @Min(value = 5, message = "Distances go from 5 to 5,000.")
                    @Max(value = 5000, message = "Distances go from 5 to 5,000.")
                    int distance,
            Stroke stroke,
            @NotNull(message = "Choose swim, kick, pull or drill.") Kind kind,
            @Min(value = 5, message = "Send-offs go from 0:05 to 60:00.")
                    @Max(value = 3600, message = "Send-offs go from 0:05 to 60:00.")
                    Integer sendOffSeconds,
            Integer paceDistance,
            @Min(value = 50, message = "Pace goes from 50% to 120%.")
                    @Max(value = 120, message = "Pace goes from 50% to 120%.")
                    Integer pacePercent,
            @Size(max = 200, message = "Keep each line's note under 200 characters.") String note) {
        public Line {
            note = note == null ? "" : note.strip();
        }

        void checkPace() {
            if ((paceDistance == null) != (pacePercent == null)) {
                throw new InvalidInputException("A pace needs both a race and a percentage.");
            }
            if (paceDistance != null && (stroke == null || kind != Kind.SWIM)) {
                throw new InvalidInputException("Only a swim with a set stroke can have a pace.");
            }
        }
    }

    private PracticeSets() {}

    /** The total in meters, or in yards when the course is a {@link Course#SCY} pool. */
    static int distance(List<Block> blocks) {
        return blocks.stream()
                .mapToInt(b -> b.rounds()
                        * b.lines().stream().mapToInt(l -> l.repeats() * l.distance()).sum())
                .sum();
    }

    static void check(List<Block> blocks) {
        blocks.forEach(b -> b.lines().forEach(Line::checkPace));
        // Also keeps the total far from the largest number an int can hold.
        if (blocks.stream().mapToLong(b -> distance(List.of(b))).sum() > 50_000) {
            throw new InvalidInputException("A practice can be at most 50,000 long. Check the rounds and repeats.");
        }
    }
}
