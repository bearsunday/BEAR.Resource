package bear.resource;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/** The headers of an answer that is put together from more than one resource. */
final class AnswerHeaders {
    private static final String CACHE_CONTROL = "Cache-Control";

    /** They say that one answer is still good, or for whom: not that another one with the same state in it is. */
    private static final Set<String> OF_ONE_ANSWER =
            Set.of("etag", "last-modified", "expires", "cache-control", "cdn-cache-control", "surrogate-control");

    private AnswerHeaders() {
    }

    /**
     * The headers of the resource, and those of its {@link Embed#SELF} it does not have.
     *
     * <p>What the self says about being kept is not taken over: a page adds what is only for its reader, such as the
     * token of a form. That it is not for everyone is, as {@code no-store}. The resource can say itself that it is
     * {@code private}, but no more than that, and nothing in place of a {@code no-store}.
     */
    static Map<String, String> of(Resource<?> own, @Nullable Resource<?> self, Collection<Response> embedded) {
        var headers = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        if (self != null) {
            self.headers().forEach((name, value) -> {
                if (!OF_ONE_ANSWER.contains(name.toLowerCase(Locale.ROOT))) {
                    headers.put(name, value);
                }
            });
        }

        headers.putAll(own.headers());
        if (self != null && (says(self, "no-store") || says(self, "private") && !says(own, "private"))) {
            headers.put(CACHE_CONTROL, "no-store");
        }

        // One reader may be refused what another gets, and the resource that has the ETag does not see it
        if (embedded.stream().anyMatch(AnswerHeaders::isRefusedAPart)) {
            headers.remove("ETag");
            headers.remove("Last-Modified");
        }

        return headers;
    }

    private static boolean says(Resource<?> resource, String directive) {
        return resource.headers().getOrDefault(CACHE_CONTROL, "").toLowerCase(Locale.ROOT).contains(directive);
    }

    private static boolean isRefusedAPart(Response response) {
        return response.resource().isError() || response.embedded().values().stream().anyMatch(AnswerHeaders::isRefusedAPart);
    }
}
