package bear.resource;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The URI of a resource: {@code app://self/todos?listId=1#link=self:goTodo?todoId=x,self:doCompleteTodo}.
 *
 * @param base scheme, host and path, which name the resource
 * @param query the parameters of the request, in the order they were written. Each is a text, or a list of texts: a name
 *     that is there twice, {@code tags=a&tags=b}, or that has brackets, {@code tags[]=a} or {@code tags[0]=a}, is one
 *     list {@code tags}, in the order of its values, whatever the numbers say
 * @param links the links to follow, in order
 */
public record AppUri(String base, Map<String, Object> query, List<LinkStep> links) {
    private static final Pattern BASE = Pattern.compile("[a-z][a-z0-9+.-]*://[^/?#]+/[^?#]*");
    private static final Pattern STEP = Pattern.compile("(self|new|crawl):([A-Za-z0-9_-]+)(?:\\?([A-Za-z0-9_.~%+=&\\[\\]-]+))?");
    private static final Pattern LIST_VALUE = Pattern.compile("(.+?)\\[\\d*]");

    public AppUri {
        query = Collections.unmodifiableMap(texts(query));
        links = List.copyOf(links);
    }

    /** @throws ResourceException with 500 for what is no URI: the program wrote it, and gives what a user sent as a query */
    public static AppUri parse(String uri) {
        var hash = uri.indexOf('#');
        var beforeHash = hash < 0 ? uri : uri.substring(0, hash);
        var question = beforeHash.indexOf('?');
        var base = question < 0 ? beforeHash : beforeHash.substring(0, question);
        if (!BASE.matcher(base).matches()) {
            throw new ResourceException(500, "Not a resource URI: " + uri);
        }

        return new AppUri(
                base,
                question < 0 ? Map.of() : parseQuery(beforeHash.substring(question + 1)),
                hash < 0 ? List.of() : parseLinks(uri.substring(hash + 1), uri));
    }

    /** The path of the resource, such as {@code /todos}. */
    public String path() {
        return base.substring(hostEnd());
    }

    /** The path and the query, as HTTP names the resource. */
    public String pathAndQuery() {
        return toString().substring(hostEnd());
    }

    /**
     * The same request with parameters added; a parameter of the same name is replaced.
     *
     * @param added a collection is a list, and an empty one is sent as such; a null is not sent
     */
    public AppUri withQuery(Map<String, ? extends @Nullable Object> added) {
        var merged = new LinkedHashMap<>(query);
        merged.putAll(texts(added));

        return new AppUri(base, merged, links);
    }

    /** A path on the host of this resource, as a {@code Location} header names it. */
    public AppUri locate(String location) {
        if (!location.startsWith("/") || location.startsWith("//")) {
            throw new LinkException(this + " has the Location " + location + "; a link follows only a path");
        }

        return parse(base.substring(0, hostEnd()) + location);
    }

    /** The URI without its links. A list is its name again for each value; an empty one has no text and is left out. */
    @Override
    public String toString() {
        var pairs = query.entrySet().stream()
                .flatMap(entry -> list(entry.getValue()).stream().map(value -> encode(entry.getKey()) + '=' + encode(value)))
                .toList();

        return pairs.isEmpty() ? base : base + '?' + String.join("&", pairs);
    }

    /** The values of a parameter: those of a list, or the one text. */
    @SuppressWarnings("unchecked")
    static List<String> list(Object value) {
        return value instanceof List<?> list ? (List<String>) list : List.of((String) value);
    }

    private static Map<String, Object> texts(Map<String, ? extends @Nullable Object> values) {
        var texts = new LinkedHashMap<String, Object>();
        values.forEach((name, value) -> {
            if (value instanceof Collection<?> list) {
                add(texts, name, list.stream().map(item -> text(name, item)).toList());
            } else if (value != null) {
                add(texts, name, value.toString());
            }
        });

        return texts;
    }

    private static String text(String name, @Nullable Object item) {
        if (item == null) {
            throw new ResourceException(400, "The list " + name + " has a null");
        }

        return item.toString();
    }

    private static void add(Map<String, Object> query, String name, Object value) {
        var item = LIST_VALUE.matcher(name);
        if (item.matches()) {
            add(query, item.group(1), list(value));
        } else {
            query.merge(name, value, (first, second) -> Stream.concat(list(first).stream(), list(second).stream()).toList());
        }
    }

    private int hostEnd() {
        return base.indexOf('/', base.indexOf("://") + 3);
    }

    private static List<LinkStep> parseLinks(String fragment, String uri) {
        if (!fragment.startsWith("link=")) {
            throw new ResourceException(500, "Not a link fragment: " + uri);
        }

        var steps = new ArrayList<LinkStep>();
        for (var text : fragment.substring("link=".length()).split(",", -1)) {
            var step = STEP.matcher(text);
            if (!step.matches()) {
                throw new ResourceException(500, "Not a link: '" + text + "' in " + uri);
            }

            steps.add(new LinkStep(
                    LinkStep.Type.valueOf(step.group(1).toUpperCase(Locale.ROOT)),
                    step.group(2),
                    step.group(3) == null ? Map.of() : parseQuery(step.group(3))));
        }

        return steps;
    }

    private static Map<String, Object> parseQuery(String query) {
        var values = new LinkedHashMap<String, Object>();
        for (var pair : query.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }

            var equals = pair.indexOf('=');
            add(
                    values,
                    decode(equals < 0 ? pair : pair.substring(0, equals)),
                    equals < 0 ? "" : decode(pair.substring(equals + 1)));
        }

        return values;
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }
}
