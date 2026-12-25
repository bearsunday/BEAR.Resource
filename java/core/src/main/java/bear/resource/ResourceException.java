package bear.resource;

/** A request that no resource method answered. {@link #code()} is the HTTP status of the reason. */
public class ResourceException extends RuntimeException {
    private final int code;

    public ResourceException(int code, String message) {
        this(code, message, null);
    }

    public ResourceException(int code, String message, @org.jspecify.annotations.Nullable Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public int code() {
        return code;
    }
}
