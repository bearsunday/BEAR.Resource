package bear.resource;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The state a request ended in, with the request that gave it: the next link is read from both.
 *
 * @param embedded the responses of the {@link Embed}s, by rel
 * @param origin the content as the resource gave it, which fills its links. A tree or a new link adds only to the
 *     {@code resource}, in the names of its JSON
 */
public record Response(Method method, AppUri uri, Resource<?> resource, Map<String, Response> embedded, @Nullable Object origin) {
    public Response {
        embedded = Collections.unmodifiableMap(new LinkedHashMap<>(embedded));
    }

    public Response(Method method, AppUri uri, Resource<?> resource, Map<String, Response> embedded) {
        this(method, uri, resource, embedded, resource.content());
    }

    public int code() {
        return resource.code();
    }

    public @Nullable Object content() {
        return resource.content();
    }

    /** Whether there is no such thing to show in a tree, as a {@link DataLoader} that has nothing for a key says. */
    boolean isAbsent() {
        return method == Method.GET && (code() == 404 || code() == 410);
    }

    Response withBody(Object body) {
        return new Response(method, uri, new Resource<>(resource.code(), resource.headers(), body, null), embedded, origin);
    }
}
