package shopper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What a server of HAL answered, and the only way on from there: its links. */
public final class State {
    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final Pattern TEMPLATE = Pattern.compile("(.*)\\{([?&])([^}]+)}");

    private final URI uri;
    private final JsonNode body;

    private State(URI uri, JsonNode body) {
        this.uri = uri;
        this.body = body;
    }

    public static State open(URI uri) {
        return send(HttpRequest.newBuilder(uri).build());
    }

    public JsonNode body() {
        return body;
    }

    public boolean offers(String rel) {
        return body.path("_links").has(rel);
    }

    /**
     * Sends what a link asks for, out of what the caller knows. A link that reads gets it in the URL; one that writes gets
     * it in the body, which no log keeps.
     */
    public State follow(String rel, Map<String, ?> known) {
        var link = body.path("_links").path(rel);
        if (link.isMissingNode()) {
            throw new IllegalStateException(uri + " offers no " + rel + ", only " + body.path("_links").propertyNames());
        }

        var href = link.path("href").asString();
        var values = new LinkedHashMap<String, Object>();
        var template = TEMPLATE.matcher(href);
        var separator = "";
        if (link.path("templated").asBoolean(false) && template.matches()) {
            href = template.group(1);
            separator = template.group(2);
            for (var name : template.group(3).split(",")) {
                if (known.containsKey(name)) {
                    values.put(name, known.get(name));
                }
            }
        }

        var method = link.path("method").asString("get").toUpperCase(Locale.ROOT);
        var writesBody = !method.equals("GET") && !method.equals("DELETE");
        if (!writesBody && !values.isEmpty()) {
            href += separator + values.entrySet().stream()
                    .map(value -> encode(value.getKey()) + "=" + encode(value.getValue().toString())).collect(Collectors.joining("&"));
        }

        var request = HttpRequest.newBuilder(uri.resolve(href));
        if (writesBody && !values.isEmpty()) {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(JsonMapper.shared().writeValueAsString(values)));
        } else {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        }

        return send(request.build());
    }

    public State follow(String rel) {
        return follow(rel, Map.of());
    }

    private static State send(HttpRequest request) {
        try {
            var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            var location = response.headers().firstValue("Location");
            if (response.statusCode() == 201 && location.isPresent()) {
                return open(response.uri().resolve(location.get()));
            }

            var body = JsonMapper.shared().readTree(response.body());
            if (response.statusCode() >= 400) {
                throw new Refused(response.statusCode(), body);
            }

            return new State(response.uri(), body);
        } catch (IOException e) {
            throw new IllegalStateException(request + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
