package app.aquahub.times;

import app.aquahub.activity.Logged;
import app.aquahub.auth.ClubUser;
import app.aquahub.swimmers.SwimmerRepository;
import app.aquahub.times.TimeRepository.AttendanceCount;
import app.aquahub.times.TimeRepository.PersonalBest;
import app.aquahub.times.TimeRepository.RecentBest;
import app.aquahub.times.TimeRepository.SwimTime;
import app.aquahub.times.TimeRepository.SwimmerBest;
import app.aquahub.web.ConflictException;
import app.aquahub.web.InvalidInputException;
import app.aquahub.web.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class TimeController {
    record TimeInput(
            @NotNull(message = "Choose an event.") Integer eventId,
            @NotNull(message = "Enter a time.") String time,
            @NotNull(message = "Choose the date it was swum.") LocalDate swumOn,
            @Size(max = 120, message = "Keep the meet name under 120 characters.") String meet) {
        TimeInput {
            meet = meet == null ? "" : meet.strip();
        }
    }

    private final TimeRepository times;
    private final SwimmerRepository swimmers;

    TimeController(TimeRepository times, SwimmerRepository swimmers) {
        this.times = times;
        this.swimmers = swimmers;
    }

    @GetMapping("/events")
    List<Event> events() {
        return times.events();
    }

    @GetMapping("/recent-bests")
    List<RecentBest> recentBests(@RequestParam LocalDate since) {
        return times.recentBests(since, 20);
    }

    @GetMapping("/rankings")
    List<SwimmerBest> ranking(@RequestParam int eventId) {
        return times.ranking(eventId);
    }

    @GetMapping("/groups/{id}/bests")
    List<SwimmerBest> groupBests(@PathVariable long id, @RequestParam Event.Course course) {
        return times.groupBests(id, course);
    }

    @GetMapping("/swimmers/{id}/attendance")
    AttendanceCount attendance(
            @PathVariable long id, @RequestParam LocalDate since, @AuthenticationPrincipal ClubUser user) {
        checkMaySee(user, id);
        return times.attendance(id, since);
    }

    @GetMapping("/swimmers/{id}/times")
    List<SwimTime> list(@PathVariable long id, @AuthenticationPrincipal ClubUser user) {
        checkMaySee(user, id);
        return times.forSwimmer(id);
    }

    @GetMapping("/swimmers/{id}/bests")
    List<PersonalBest> bests(@PathVariable long id, @AuthenticationPrincipal ClubUser user) {
        checkMaySee(user, id);
        return times.bests(id);
    }

    @PostMapping("/swimmers/{id}/times")
    @ResponseStatus(HttpStatus.CREATED)
    @Logged("Added a time")
    void add(@PathVariable long id, @Valid @RequestBody TimeInput input) {
        swimmers.get(id);
        Event event = times.event(input.eventId()).orElseThrow(() -> new InvalidInputException("Choose an event."));
        int cs = SwimClock.parse(input.time());
        SwimClock.checkPlausible(cs, event.distance());
        // One day of slack, because the server's clock may be a time zone behind the club.
        if (input.swumOn().isAfter(LocalDate.now().plusDays(1))) {
            throw new InvalidInputException("That date is in the future.");
        }
        if (!times.add(id, event.id(), cs, input.swumOn(), input.meet(), null)) {
            throw new ConflictException("That time is already recorded.");
        }
    }

    @DeleteMapping("/swimmers/{id}/times/{timeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Logged("Deleted a time")
    void delete(@PathVariable long id, @PathVariable long timeId) {
        if (!times.delete(id, timeId)) {
            throw new NotFoundException("Time");
        }
    }

    private static void checkMaySee(ClubUser user, long swimmerId) {
        if (!user.maySee(swimmerId)) {
            throw new NotFoundException("Swimmer");
        }
    }
}
