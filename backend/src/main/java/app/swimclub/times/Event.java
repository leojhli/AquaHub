package app.swimclub.times;

public record Event(int id, int distance, Stroke stroke, Course course) {
    public enum Stroke {
        FREE,
        BACK,
        BREAST,
        FLY,
        IM
    }

    /** SCM is a 25 m pool, LCM a 50 m pool and SCY a 25 yard pool. */
    public enum Course {
        SCM,
        LCM,
        SCY
    }
}
