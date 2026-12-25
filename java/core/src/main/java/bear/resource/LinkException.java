package bear.resource;

/** A link that is not declared, or that cannot be followed. */
public final class LinkException extends ResourceException {
    public LinkException(String message) {
        super(500, message);
    }
}
