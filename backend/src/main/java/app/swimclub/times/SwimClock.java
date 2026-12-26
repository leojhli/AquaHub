package app.swimclub.times;

import app.swimclub.web.InvalidInputException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts between written swim times such as 1:02.45 and whole hundredths of a second. */
public final class SwimClock {
    private static final Pattern WRITTEN = Pattern.compile("(?:(\\d{1,2}):)?(\\d{1,2})(?:\\.(\\d{1,2}))?");

    // 50 m in 16.5 seconds. Every world record is slower than this pace.
    private static final int FASTEST_CS_PER_UNIT = 33;

    private SwimClock() {}

    public static int parse(String written) {
        Matcher m = WRITTEN.matcher(written.strip());
        if (!m.matches()) {
            throw new InvalidInputException("Write the time like 28.31 or 1:02.45.");
        }
        int minutes = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
        int seconds = Integer.parseInt(m.group(2));
        if (m.group(1) != null && seconds > 59) {
            throw new InvalidInputException("Seconds after a colon go up to 59.");
        }
        String fraction = m.group(3) == null ? "0" : m.group(3);
        int hundredths = Integer.parseInt(fraction) * (fraction.length() == 1 ? 10 : 1);
        return (minutes * 60 + seconds) * 100 + hundredths;
    }

    public static String format(int cs) {
        int minutes = cs / 6000;
        int seconds = cs / 100 % 60;
        return minutes > 0
                ? "%d:%02d.%02d".formatted(minutes, seconds, cs % 100)
                : "%d.%02d".formatted(seconds, cs % 100);
    }

    /** Catches slips such as a missing minute, which would otherwise become a false personal best. */
    public static void checkPlausible(int cs, int distance) {
        if (cs < distance * FASTEST_CS_PER_UNIT) {
            throw new InvalidInputException(
                    format(cs) + " is faster than any world record for a " + distance + ". Check the time.");
        }
    }
}
