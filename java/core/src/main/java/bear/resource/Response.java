package bear.resource;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** The state a request ended in, with the request that gave it: the next link is read from both. Only a client makes one. */
public final class Response {
    private final Method method;
    private final AppUri uri;
    private final Resource<?> resource;
    private final List<Link> declared;
    private final Map<String, Response> embedded;
    private final @Nullable Object origin;

    private Response(
            Method method, AppUri uri, Resource<?> resource, List<Link> declared, Map<String, Response> embedded, @Nullable Object origin) {
        this.method = method;
        this.uri = uri;
        this.resource = resource;
        this.declared = List.copyOf(declared);
        this.embedded = Collections.unmodifiableMap(new LinkedHashMap<>(embedded));
        this.origin = origin;
    }

    Response(Method method, AppUri uri, Resource<?> resource, List<Link> declared, Map<String, Response> embedded) {
        this(method, uri, resource, declared, embedded, resource.content());
    }

    public Method method() {
        return method;
    }

    public AppUri uri() {
        return uri;
    }

    public Resource<?> resource() {
        return resource;
    }

    /**
     * The links that can follow this state: those the method declares, and those of the resource it shows as
     * {@link Embed#SELF}, without what the state withholds. A refused request has none.
     */
    public List<Link> links() {
        return resource.isError() ? List.of() : declared.stream().filter(link -> !resource.withheld().contains(link.rel())).toList();
    }

    /** With those the state withholds. */
    List<Link> declared() {
        return declared;
    }

    /** The responses of the {@link Embed}s, by rel. */
    public Map<String, Response> embedded() {
        return embedded;
    }

    /**
     * The content as the resource gave it, which fills its links. A tree or a new link adds only to the
     * {@link #resource()}, in the names of its JSON.
     */
    public @Nullable Object origin() {
        return origin;
    }

    public int code() {
        return resource.code();
    }

    public @Nullable Object content() {
        return resource.content();
    }

    /**
     * The body, for a caller that needs one: {@code client.get("app://self/todo?todoId=1").body(Todo.class)}. Whoever can
     * go on without it looks at {@link #code()} first.
     *
     * @throws ResourceException with 500, when the request was refused or the body is not of the type
     */
    public <T> T body(Class<T> type) {
        var body = resource.body();
        if (type.isInstance(body)) {
            return type.cast(body);
        }

        var name = type.getSimpleName();

        throw new ResourceException(500, uri + (resource.isError() ? " answered " + code() + ", which has no " + name
                : body == null ? " has no body, and so no " + name : " has a " + body.getClass().getSimpleName() + ", not a " + name));
    }

    /**
     * What a page answers a form with: 303 to the {@code Location} the resource gave, whatever its code, and otherwise
     * the state or the refusal as it is. What the state withholds stays behind: the page has links of its own.
     */
    @SuppressWarnings("unchecked")
    public Resource<Object> forward() {
        var location = resource.location();

        return location != null && !resource.isError() ? Resource.seeOther(location) : (Resource<Object>) resource.withoutWithheld();
    }

    /** Whether there is no such thing to show in a tree, as a {@link DataLoader} that has nothing for a key says. */
    boolean isAbsent() {
        return method == Method.GET && (code() == 404 || code() == 410);
    }

    Response withBody(Object body) {
        return new Response(method, uri, resource.withBody(body), declared, embedded, origin);
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof Response response && method == response.method && uri.equals(response.uri)
                && resource.equals(response.resource) && embedded.equals(response.embedded) && Objects.equals(origin, response.origin);
    }

    @Override
    public int hashCode() {
        return Objects.hash(method, uri, resource);
    }

    @Override
    public String toString() {
        return method + " " + uri + " " + resource + (embedded.isEmpty() ? "" : " embedded=" + embedded);
    }
}
