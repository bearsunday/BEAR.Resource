package orders.domain;

@FunctionalInterface
public interface IdGenerator {
    /** A new UUID. */
    String next();
}
