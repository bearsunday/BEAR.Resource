package bear.resource;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The state a request ended in, with the request that gave it: the next link is read from both.
 *
 * @param embedded the responses of the {@link Embed}s, by rel
 */
public record Response(Method method, AppUri uri, Resource<?> resource, Map<String, Response> embedded) {
    public Response {
        embedded = Collections.unmodifiableMap(new LinkedHashMap<>(embedded));
    }

    public int code() {
        return resource.code();
    }

    public @Nullable Object content() {
        return resource.content();
    }

    Response withBody(Object body) {
        return new Response(method, uri, new Resource<>(resource.code(), resource.headers(), body, null, resource.withheld()), embedded);
    }
}
