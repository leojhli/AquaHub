package app.swimclub.web;

/** The request is well formed but clashes with what is already stored. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
