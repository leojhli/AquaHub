package app.aquahub.practices;

import app.aquahub.activity.Logged;
import app.aquahub.auth.ClubUser;
import app.aquahub.auth.Role;
import app.aquahub.practices.PracticeRepository.Attendance;
import app.aquahub.practices.PracticeRepository.Practice;
import app.aquahub.swimmers.SwimmerRepository;
import app.aquahub.web.InvalidInputException;
import app.aquahub.web.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/practices")
class PracticeController {
    record WeekCopy(
            @NotNull(message = "Choose a week.") LocalDate from, @NotNull(message = "Choose a week.") LocalDate to) {}

    record WeekCopied(int added) {}

    record AttendanceInput(@NotNull(message = "Say who was there.") Set<Long> presentIds) {}

    private final PracticeRepository practices;
    private final SwimmerRepository swimmers;

    PracticeController(PracticeRepository practices, SwimmerRepository swimmers) {
        this.practices = practices;
        this.swimmers = swimmers;
    }

    /** Coaches get every group's practices. Swimmers get their own group's. */
    @GetMapping
    List<Practice> list(
            @RequestParam LocalDate from, @RequestParam LocalDate to, @AuthenticationPrincipal ClubUser user) {
        return user.role() == Role.COACH
                ? practices.list(from, to)
                : practices.listForSwimmer(from, to, user.swimmerId());
    }

    @GetMapping("/{id}")
    Practice get(@PathVariable long id, @AuthenticationPrincipal ClubUser user) {
        Practice practice = practices.get(id);
        if (user.role() != Role.COACH
                && !Objects.equals(swimmers.get(user.swimmerId()).groupId(), practice.groupId())) {
            throw new NotFoundException("Practice");
        }
        return practice;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Practice create(@Valid @RequestBody PracticeInput input) {
        PracticeSets.check(input.sets());
        return practices.get(practices.create(input));
    }

    @PutMapping("/{id}")
    Practice update(@PathVariable long id, @Valid @RequestBody PracticeInput input) {
        PracticeSets.check(input.sets());
        practices.update(id, input);
        return practices.get(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        practices.delete(id);
    }

    @PostMapping("/copy-week")
    WeekCopied copyWeek(@Valid @RequestBody WeekCopy copy) {
        if (copy.to().isBefore(copy.from().plusDays(7))) {
            throw new InvalidInputException("Copy to a later week.");
        }
        return new WeekCopied(practices.copyWeek(copy.from(), copy.to()));
    }

    @GetMapping("/{id}/attendance")
    List<Attendance> attendance(@PathVariable long id) {
        practices.get(id);
        return practices.attendance(id);
    }

    @PutMapping("/{id}/attendance")
    @Logged("Took attendance")
    List<Attendance> takeAttendance(@PathVariable long id, @Valid @RequestBody AttendanceInput input) {
        practices.get(id);
        practices.takeAttendance(id, input.presentIds());
        return practices.attendance(id);
    }
}
