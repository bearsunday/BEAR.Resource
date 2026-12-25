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

    /** The answer is another resource: a path on the same host, such as {@code /todo?todoId=1}. */
    public static <T> Resource<T> seeOther(String location) {
        return new Resource<>(303, Map.of(LOCATION, location), null, null);
    }

    public static <T> Resource<T> notFound(Object problem) {
        return new Resource<>(404, Map.of(), null, problem);
    }

    public boolean isError() {
        return code >= 400;
    }

    /** What the client sees: the body, or the problem of a refused request. */
    public @Nullable Object content() {
        return problem != null ? problem : body;
    }
}
