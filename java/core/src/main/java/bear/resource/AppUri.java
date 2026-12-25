package bear.resource;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The URI of a resource: {@code app://self/todos?listId=1#link=self:goTodo?todoId=x,self:doCompleteTodo}.
 *
 * @param base scheme, host and path, which name the resource
 * @param query the parameters of the request, in the order they were written
 * @param links the links to follow, in order
 */
public record AppUri(String base, Map<String, String> query, List<LinkStep> links) {
    private static final Pattern BASE = Pattern.compile("[a-z][a-z0-9+.-]*://[^/?#]+/[^?#]*");
    private static final Pattern STEP = Pattern.compile("(self|new|crawl):([A-Za-z0-9_-]+)(?:\\?([A-Za-z0-9_.~%+=&-]+))?");

    public AppUri {
        query = Collections.unmodifiableMap(new LinkedHashMap<>(query));
        links = List.copyOf(links);
    }

    public static AppUri parse(String uri) {
        var hash = uri.indexOf('#');
        var beforeHash = hash < 0 ? uri : uri.substring(0, hash);
        var question = beforeHash.indexOf('?');
        var base = question < 0 ? beforeHash : beforeHash.substring(0, question);
        if (!BASE.matcher(base).matches()) {
            throw new ResourceException(400, "Not a resource URI: " + uri);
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

    /** The same request with parameters added; a parameter of the same name is replaced. */
    public AppUri withQuery(Map<String, String> added) {
        var merged = new LinkedHashMap<>(query);
        merged.putAll(added);

        return new AppUri(base, merged, links);
    }

    /** A path on the host of this resource, as a {@code Location} header names it. */
    public AppUri locate(String location) {
        if (!location.startsWith("/") || location.startsWith("//")) {
            throw new LinkException(this + " has the Location " + location + "; a link follows only a path");
        }

        return parse(base.substring(0, hostEnd()) + location);
    }

    /** The URI without its links. */
    @Override
    public String toString() {
        return query.isEmpty() ? base : base + '?' + query.entrySet().stream()
                .map(entry -> encode(entry.getKey()) + '=' + encode(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    private int hostEnd() {
        return base.indexOf('/', base.indexOf("://") + 3);
    }

    private static List<LinkStep> parseLinks(String fragment, String uri) {
        if (!fragment.startsWith("link=")) {
            throw new ResourceException(400, "Not a link fragment: " + uri);
        }

        var steps = new ArrayList<LinkStep>();
        for (var text : fragment.substring("link=".length()).split(",", -1)) {
            var step = STEP.matcher(text);
            if (!step.matches()) {
                throw new ResourceException(400, "Not a link: '" + text + "' in " + uri);
            }

            steps.add(new LinkStep(
                    LinkStep.Type.valueOf(step.group(1).toUpperCase(Locale.ROOT)),
                    step.group(2),
                    step.group(3) == null ? Map.of() : parseQuery(step.group(3))));
        }

        return steps;
    }

    private static Map<String, String> parseQuery(String query) {
        var values = new LinkedHashMap<String, String>();
        for (var pair : query.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }

            var equals = pair.indexOf('=');
            values.put(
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
