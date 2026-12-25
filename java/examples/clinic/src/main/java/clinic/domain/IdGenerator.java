package clinic.domain;

@FunctionalInterface
public interface IdGenerator {
    /** A new UUID, which nobody guesses. */
    String next();
}
