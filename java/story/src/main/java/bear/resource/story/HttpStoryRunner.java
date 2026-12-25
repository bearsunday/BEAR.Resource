package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.AppUri;
import bear.resource.LinkStep;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import tools.jackson.databind.json.JsonMapper;

/**
 * Follows a story over HTTP with the links the responses offer: {@code _links} of HAL, or the {@code <a>} and
 * {@code <form>} of a page that have the rel as a class. The rules are those of BEAR.DevTools' LinkFollower.
 *
 * <p>One runner is one user: it keeps the cookies.
 */
public final class HttpStoryRunner {
    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER).cookieHandler(new CookieManager()).build();
    private final URI base;
    private final Map<String, String> headers;

    /** @param headers sent with every request */
    public HttpStoryRunner(URI base, Map<String, String> headers) {
        this.base = base;
        this.headers = Map.copyOf(headers);
    }

    /** A response: what the user sees. */
    public record Page(int code, String path, String contentType, @Nullable String location, String view) {
        boolean isJson() {
            return contentType.contains("json");
        }

        private boolean redirects() {
            return code == 303 || code == 201 && location != null;
        }
    }

    /** What a rel of a page leads to, with the fields a browser sends with it. */
    private record Affordance(String method, String href, Map<String, String> fields) {
    }

    /** Checks the code and the path of the end, and the body where it is JSON. */
    public Page run(Story story) {
        if (!story.files().isEmpty()) {
            throw new UnsupportedOperationException("Files are not sent yet: " + story);
        }

        var end = follow(story.uri());
        assertThat(end.code()).as("code of " + end.path()).isEqualTo(story.code());
        assertThat(end.path()).as("path").isEqualTo(story.path());
        if (end.isJson()) {
            BodyAssert.assertBody(end.view(), story.body());
        }

        return end;
    }

    /** The page the links of a URI lead to. An error ends the way. */
    public Page follow(String uri) {
        var start = AppUri.parse(uri);
        var current = locate(send("GET", start.path(), start.query()));
        for (var step : start.links()) {
            if (current.code() >= 400) {
                return current;
            }

            if (step.type() != LinkStep.Type.SELF) {
                throw new UnsupportedOperationException("Only self links are followed over HTTP: " + step);
            }

            current = locate(follow(step, current));
        }

        return current;
    }

    /** Sends one request, as to sign in before a story. */
    public Page send(String method, String path, Map<String, String> query) {
        var encoded = query.entrySet().stream()
                .map(field -> encode(field.getKey()) + '=' + encode(field.getValue())).collect(Collectors.joining("&"));
        var hasBody = !method.equals("GET") && !method.equals("DELETE");
        var request = HttpRequest.newBuilder(base.resolve(hasBody || encoded.isEmpty() ? path : path + '?' + encoded))
                .method(method, hasBody ? HttpRequest.BodyPublishers.ofString(encoded) : HttpRequest.BodyPublishers.noBody());
        headers.forEach(request::setHeader);
        if (hasBody) {
            request.setHeader("Content-Type", "application/x-www-form-urlencoded");
        }

        try {
            var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());

            return new Page(
                    response.statusCode(),
                    path,
                    response.headers().firstValue("Content-Type").orElse(""),
                    response.headers().firstValue("Location").orElse(null),
                    response.body());
        } catch (IOException e) {
            throw new IllegalStateException(method + " " + path + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private Page follow(LinkStep step, Page current) {
        var link = current.isJson() ? hal(step.rel(), current) : html(step.rel(), current);
        if (link == null) {
            throw new AssertionError("%s offers no rel:%s:%n%s".formatted(current.path(), step.rel(), current.view()));
        }

        var href = Href.parse(link.href());
        var query = new LinkedHashMap<>(link.fields());
        query.putAll(href.query());
        query.putAll(step.query());

        return send(link.method(), href.path(), query);
    }

    /** The page itself, or the one the Location of a 303 or a 201 names. */
    private Page locate(Page page) {
        if (!page.redirects()) {
            return page;
        }

        var location = page.location();
        // A server may send the whole URL of its own path
        var origin = base.resolve("/").toString();
        if (location != null && location.startsWith(origin)) {
            location = location.substring(origin.length() - 1);
        }

        if (location == null || !location.startsWith("/") || location.startsWith("//")) {
            throw new AssertionError("%s answered %d with the Location %s; a link follows only a path".formatted(page.path(), page.code(), location));
        }

        var href = Href.parse(location);
        var located = send("GET", href.path(), href.query());
        if (located.redirects()) {
            throw new AssertionError(located.path() + ", the Location of " + page.path() + ", redirects again");
        }

        return located;
    }

    private static @Nullable Affordance hal(String rel, Page page) {
        var link = JsonMapper.shared().readTree(page.view()).path("_links").path(rel);
        if (!link.path("href").isString()) {
            return null;
        }

        // What the template asks for comes with the query of the story
        var href = link.path("href").asString().replaceAll("\\{[^}]*}", "");

        return new Affordance(link.path("method").asString("get").toUpperCase(Locale.ROOT), href, Map.of());
    }

    private static @Nullable Affordance html(String rel, Page page) {
        for (var element : Jsoup.parse(page.view()).select("a[href], area[href], link[href], form[action]")) {
            if (!element.hasClass(rel) && !element.attr("rel").matches("(?:.*\\s)?" + rel + "(?:\\s.*)?")) {
                continue;
            }

            if (!element.nameIs("form")) {
                return new Affordance("GET", element.attr("href"), Map.of());
            }

            return new Affordance(element.attr("method").equalsIgnoreCase("post") ? "POST" : "GET", element.attr("action"), fields(element));
        }

        return null;
    }

    /** What a browser sends on Enter: the hidden inputs and the first submit button. */
    private static Map<String, String> fields(Element form) {
        var fields = new LinkedHashMap<String, String>();
        var submitted = false;
        for (var control : form.select("input, button")) {
            var type = control.attr("type").toLowerCase(Locale.ROOT);
            var submits = control.nameIs("button") ? !type.equals("button") && !type.equals("reset") : type.equals("submit") || type.equals("image");
            if (submits && submitted || !submits && !type.equals("hidden")) {
                continue;
            }

            submitted |= submits;
            if (!type.equals("image") && !control.attr("name").isEmpty() && !control.hasAttr("disabled")) {
                fields.put(control.attr("name"), control.attr("value"));
            }
        }

        return fields;
    }

    /** A path and its query, without the fragment, which names a part of the page. */
    private record Href(String path, Map<String, String> query) {
        static Href parse(String href) {
            var parts = href.split("#", 2)[0].split("\\?", 2);
            var query = new LinkedHashMap<String, String>();
            if (parts.length == 2) {
                for (var pair : parts[1].split("&")) {
                    if (!pair.isEmpty()) {
                        var field = pair.split("=", 2);
                        query.put(decode(field[0]), field.length == 2 ? decode(field[1]) : "");
                    }
                }
            }

            return new Href(parts[0], query);
        }
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }
}
