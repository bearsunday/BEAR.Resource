package bear.resource;

import org.jspecify.annotations.Nullable;

/** The state a request ended in, with the request that gave it: the next link is read from both. */
public record Response(Method method, AppUri uri, Resource<?> resource) {
    public int code() {
        return resource.code();
    }

    public @Nullable Object content() {
        return resource.content();
    }
}
