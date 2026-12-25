package bear.resource;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A request that no resource method answered. {@link #code()} is the HTTP status of the reason: 400 for an input that
 * does not fit, and 500 for a mistake of the program, such as the URI of no resource.
 */
public class ResourceException extends RuntimeException {
    private final int code;
    private final String resource;
    private final List<InputError> errors;

    public ResourceException(int code, String message) {
        this(code, message, null);
    }

    public ResourceException(int code, String message, @Nullable Throwable cause) {
        this(code, message, cause, "", List.of());
    }

    private ResourceException(int code, String message, @Nullable Throwable cause, String resource, List<InputError> errors) {
        super(message, cause);
        this.code = code;
        this.resource = resource;
        this.errors = List.copyOf(errors);
    }

    /** An input that does not fit the parameters of a method of the resource class, or their schema. */
    public static ResourceException input(Class<?> resource, String message, List<InputError> errors, @Nullable Throwable cause) {
        var uri = resource.getAnnotation(ResourceUri.class);

        return new ResourceException(400, message, cause, uri == null ? "" : uri.value(), errors);
    }

    public int code() {
        return code;
    }

    /** The URI of the resource that {@link #errors()} are about; empty when there are none. */
    public String resource() {
        return resource;
    }

    /** What is wrong with each field; empty when the request failed for another reason. */
    public List<InputError> errors() {
        return errors;
    }
}
