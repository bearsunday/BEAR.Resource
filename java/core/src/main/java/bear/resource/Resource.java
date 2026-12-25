package bear.resource;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * The state a resource method returns.
 *
 * <p>A refused request has a {@link #problem()} and no {@link #body()}, so that {@code T} stays the type of the resource.
 * It never changes: {@link #withHeader} gives another one. It can be written as bytes when its body can.
 */
public final class Resource<T> implements Serializable {
    public static final String LOCATION = "Location";

    private static final String CACHE_CONTROL = "Cache-Control";

    private final int code;
    private final Map<String, String> headers;
    private final @Nullable T body;
    private final @Nullable Object problem;
    private final Set<String> withheld;

    private Resource(int code, Map<String, String> headers, @Nullable T body, @Nullable Object problem, Set<String> withheld) {
        this.code = code;
        this.headers = Collections.unmodifiableMap(byName(headers));
        this.body = body;
        this.problem = problem;
        this.withheld = Collections.unmodifiableSet(new LinkedHashSet<>(withheld));
    }

    public static <T> Resource<T> ok(T body) {
        return of(200, body);
    }

    /** The body is only what is embedded: the state of a page, as a rule. */
    public static <T> Resource<T> empty() {
        return of(200, null);
    }

    /**
     * Any other code that does not refuse, such as {@code of(202, body)} or {@code of(204, null)}.
     *
     * @throws IllegalArgumentException for a code that means something else than what is there
     */
    public static <T> Resource<T> of(int code, @Nullable T body) {
        if (code < 100 || code >= 400) {
            throw new IllegalArgumentException(code + " is not the code of a state; to refuse is refused(" + code + ", problem)");
        }

        if (code == 303) {
            throw new IllegalArgumentException("303 needs a Location: seeOther(location)");
        }

        if (body != null && (code == 204 || code == 304)) {
            throw new IllegalArgumentException(code + " has no body");
        }

        return new Resource<>(code, Map.of(), body, null, Set.of());
    }

    /** @param location the path of the resource that was made, such as {@code /todo?todoId=1} */
    public static <T> Resource<T> created(String location, T body) {
        return new Resource<>(201, Map.of(LOCATION, location), body, null, Set.of());
    }

    /** The answer is another resource: a path on the same host, such as {@code /todo?todoId=1}. */
    public static <T> Resource<T> seeOther(String location) {
        return new Resource<>(303, Map.of(LOCATION, location), null, null, Set.of());
    }

    public static <T> Resource<T> notFound(Object problem) {
        return refused(404, problem);
    }

    /** The request is right but the state of the resource does not allow it. */
    public static <T> Resource<T> conflict(Object problem) {
        return refused(409, problem);
    }

    /** @param code 400 or above */
    public static <T> Resource<T> refused(int code, Object problem) {
        if (code < 400 || code > 599) {
            throw new IllegalArgumentException(code + " does not refuse; the code of a refusal is 400 to 599");
        }

        return new Resource<>(code, Map.of(), null, Objects.requireNonNull(problem, "A refusal needs its problem"), Set.of());
    }

    private static Map<String, String> byName(Map<String, String> headers) {
        var names = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        names.putAll(headers);

        return names;
    }

    /** The same with a header, in place of one of that name. */
    public Resource<T> withHeader(String name, String value) {
        var added = byName(headers);
        // Otherwise the name would stay as it was first written
        added.remove(name);
        added.put(name, value);

        return new Resource<>(code, added, body, problem, withheld);
    }

    /**
     * Leaves out links the method declares, because this state does not allow them. A client, or a page, then sees what
     * can be done without knowing what the state means. It is no guard: a request can still come, and is refused with a 409.
     *
     * @param rels each that of a {@link Link} of the method, or of the resource it shows as {@link Embed#SELF}
     */
    public Resource<T> withhold(String... rels) {
        var all = new LinkedHashSet<>(withheld);
        all.addAll(List.of(rels));

        return new Resource<>(code, headers, body, problem, all);
    }

    /**
     * This state for a page that shows it: with the headers of the page, which win, and without what either withholds.
     * Only a {@code no-store} stays in any case: a page of what must not be kept must not be kept.
     */
    Resource<T> shownBy(Resource<?> page) {
        var laid = withhold(page.withheld.toArray(String[]::new));
        for (var header : page.headers.entrySet()) {
            var kept = header.getKey().equalsIgnoreCase(CACHE_CONTROL) ? headers.get(CACHE_CONTROL) : null;
            if (kept == null || !kept.toLowerCase(Locale.ROOT).contains("no-store")) {
                laid = laid.withHeader(header.getKey(), header.getValue());
            }
        }

        return laid;
    }

    /** The same state after something was added to its body. */
    Resource<Object> withBody(Object body) {
        return new Resource<>(code, headers, body, null, withheld);
    }

    public int code() {
        return code;
    }

    /** By name, whether in capital letters or not. */
    public Map<String, String> headers() {
        return headers;
    }

    public @Nullable T body() {
        return body;
    }

    public @Nullable Object problem() {
        return problem;
    }

    Resource<T> withoutWithheld() {
        return withheld.isEmpty() ? this : new Resource<>(code, headers, body, problem, Set.of());
    }

    /** The rels of the links that cannot follow this state. {@link Response#links()} has those that can. */
    public Set<String> withheld() {
        return withheld;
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

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof Resource<?> resource && code == resource.code && headers.equals(resource.headers)
                && Objects.equals(body, resource.body) && Objects.equals(problem, resource.problem) && withheld.equals(resource.withheld);
    }

    @Override
    public int hashCode() {
        // Without the headers: the hash of a map tells the letters of a name apart
        return Objects.hash(code, body, problem);
    }

    @Override
    public String toString() {
        return "Resource[code=" + code + ", headers=" + headers + ", " + (isError() ? "problem=" : "body=") + content()
                + (withheld.isEmpty() ? "" : ", withheld=" + withheld) + "]";
    }
}
