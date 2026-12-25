package bear.resource;

import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The state a resource method returns.
 *
 * <p>A refused request has a {@code problem} and no {@code body}, so that {@code T} stays the type of the resource.
 */
public record Resource<T>(int code, Map<String, String> headers, @Nullable T body, @Nullable Object problem) {
    public static final String LOCATION = "Location";

    public Resource {
        headers = Map.copyOf(headers);
    }

    public static <T> Resource<T> ok(T body) {
        return new Resource<>(200, Map.of(), body, null);
    }

    /** The body is only what is embedded: the state of a page, as a rule. */
    public static <T> Resource<T> empty() {
        return new Resource<>(200, Map.of(), null, null);
    }

    /** @param location the path of the resource that was made, such as {@code /todo?todoId=1} */
    public static <T> Resource<T> created(String location, T body) {
        return new Resource<>(201, Map.of(LOCATION, location), body, null);
    }

    /** The answer is another resource: a path on the same host, such as {@code /todo?todoId=1}. */
    public static <T> Resource<T> seeOther(String location) {
        return new Resource<>(303, Map.of(LOCATION, location), null, null);
    }

    public static <T> Resource<T> notFound(Object problem) {
        return refused(404, problem);
    }

    /** The request is right but the state of the resource does not allow it. */
    public static <T> Resource<T> conflict(Object problem) {
        return refused(409, problem);
    }

    public static <T> Resource<T> refused(int code, Object problem) {
        return new Resource<>(code, Map.of(), null, problem);
    }

    /** The path of the resource that was made or that has the answer. */
    public @Nullable String location() {
        return headers.get(LOCATION);
    }

    public boolean isError() {
        return code >= 400;
    }

    /** What the client sees: the body, or the problem of a refused request. */
    public @Nullable Object content() {
        return problem != null ? problem : body;
    }
}
