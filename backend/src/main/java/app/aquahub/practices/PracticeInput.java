package app.aquahub.practices;

import app.aquahub.practices.PracticeSets.Block;
import app.aquahub.times.Event.Course;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record PracticeInput(
        @NotNull(message = "Choose a group.") Long groupId,
        @NotBlank(message = "Give the practice a title.")
                @Size(max = 120, message = "Keep the title under 120 characters.")
                String title,
        @NotNull(message = "Choose a date.") LocalDate practiceDate,
        @NotNull(message = "Choose a start time.") LocalTime startTime,
        @NotNull(message = "Enter how long the practice lasts.")
                @Min(value = 1, message = "A practice lasts at least 1 minute.")
                @Max(value = 600, message = "A practice lasts at most 600 minutes.")
                Integer durationMinutes,
        @Size(max = 120, message = "Keep the location under 120 characters.") String location,
        @Size(max = 5000, message = "Keep the notes under 5,000 characters.") String notes,
        @NotNull(message = "Choose a pool.") Course course,
        @Size(max = 30, message = "A practice has at most 30 parts.") List<@NotNull @Valid Block> sets) {
    public PracticeInput {
        title = title == null ? null : title.strip();
        location = location == null ? "" : location.strip();
        notes = notes == null ? "" : notes.strip();
        sets = sets == null ? List.of() : sets;
    }
}
