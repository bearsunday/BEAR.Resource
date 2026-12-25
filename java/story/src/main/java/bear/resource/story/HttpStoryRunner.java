package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.AppUri;
import bear.resource.LinkStep;
import bear.resource.UploadedFile;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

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

    /** The path of the base: what comes before a path of the application. */
    private final String place;
    private final Map<String, String> headers;
    private final String fixtureDir;
    private final Set<String> hidden;
    private final HttpLog records;
    private @Nullable HttpLog log;

    public HttpStoryRunner(URI base, Map<String, String> headers) {
        this(base, headers, "/kata");
    }

    /**
     * @param base with a path when the resources are not at the root, as in {@code http://localhost:8080/api}
     * @param headers sent with every request to the scheme, host and port of the base
     * @param fixtureDir the classpath directory the files of a story are read from, as {@link StoryRunner} does
     */
    public HttpStoryRunner(URI base, Map<String, String> headers, String fixtureDir) {
        this(base, headers, fixtureDir, Set.of());
    }

    /**
     * @param hidden the names of the values the log for the Story Docs does not have, as {@link SemanticLog} hides them:
     *     in a request, a URL, JSON and the fields of a form. The words of a page stay
     */
    public HttpStoryRunner(URI base, Map<String, String> headers, String fixtureDir, Set<String> hidden) {
        this.hidden = Set.copyOf(hidden);
        this.base = base;
        this.place = base.getRawPath().replaceFirst("/$", "");
        this.fixtureDir = fixtureDir;
        this.headers = Map.copyOf(headers);
        this.records = new HttpLog(headers, hidden);
    }

    /** A response: what the user sees. The path is that of the application, without the path of the base. */
    public record Page(int code, String path, String contentType, @Nullable String location, String view) {
        boolean isJson() {
            return contentType.contains("json");
        }

        /**
         * The state with what a new link leads to under its rel. HTML stays as it is. An error is the answer, except
         * where nothing is there to read, and where the user is refused what they try.
         */
        private Page with(String rel, Page linked, boolean isRead) {
            var absent = isRead && (linked.code() == 404 || linked.code() == 410);
            var refused = !isRead && linked.code() < 500 && linked.code() != 404 && linked.code() != 405;
            if (linked.code() >= 400 && !absent && !refused) {
                return linked;
            }

            var json = JsonMapper.shared();
            if (!isJson() || !linked.isJson() && !absent || !(json.readTree(view) instanceof ObjectNode state)) {
                return this;
            }

            state.set(rel, absent ? json.nullNode() : json.readTree(linked.view()));

            return new Page(code, path, contentType, location, state.toString());
        }

        private boolean redirects() {
            return code == 303 || code == 201 && location != null;
        }
    }

    /** What a rel of a page leads to, with the fields a browser sends with it. */
    private record Affordance(String method, String href, Map<String, Object> fields) {
    }

    /** Checks the code and the path of the end, and the body where it is JSON. */
    public Page run(Story story) {
        var requests = new HttpLog(headers, hidden);
        var way = headers.getOrDefault("Accept", "").contains("html") ? "html" : "http";

        return StoryOutput.recorded(story, way, () -> {
            log = requests;
            try {
                return check(story);
            } finally {
                log = null;
                StoryOutput.log(story, way, requests.text());
            }
        });
    }

    private Page check(Story story) {
        var end = follow(story.uri(), Fixtures.files(story, fixtureDir));
        assertThat(end.code()).as("code of " + end.path()).isEqualTo(story.code());
        assertThat(end.path()).as("path").isEqualTo(story.path());
        if (end.isJson()) {
            BodyAssert.assertBody(end.view(), story.body(), body -> records.body(end.code(), end.contentType(), body));
        }

        return end;
    }

    /** The page the links of a URI lead to. An error ends the way. */
    public Page follow(String uri) {
        return follow(uri, Map.of());
    }

    /** @param files sent with the first link that posts */
    public Page follow(String uri, Map<String, UploadedFile> files) {
        var unsent = files;
        var start = AppUri.parse(uri);
        var current = locate(send("GET", start.path(), start.query()));
        for (var step : start.links()) {
            if (current.code() >= 400) {
                return current;
            }

            if (step.type() == LinkStep.Type.CRAWL) {
                throw new UnsupportedOperationException("A crawl is not followed over HTTP: " + step);
            }

            var request = request(step, current);
            var posts = request.method().equals("POST");
            var linked = locate(send(request.method(), request.href(), request.fields(), posts ? unsent : Map.of()));
            current = step.type() == LinkStep.Type.NEW ? current.with(step.rel(), linked, request.method().equals("GET")) : linked;
            unsent = posts ? Map.of() : unsent;
        }

        return current;
    }

    /**
     * Sends one request, as to sign in before a story.
     *
     * @param path of the application, without the path of the base
     * @param query a collection is sent as its name again for each value, and a record in it as a row
     */
    public Page send(String method, String path, Map<String, ?> query) {
        return send(method, place + path, query, Map.of());
    }

    record Field(String name, String value) {
    }

    private static List<Field> fields(Map<String, ?> query) {
        return AppUri.parse("app://self/").withQuery(query).fields().stream().map(field -> new Field(field.getKey(), field.getValue())).toList();
    }

    private static String encoded(List<Field> fields) {
        return String.join("&", fields.stream().map(field -> encode(field.name()) + '=' + encode(field.value())).toList());
    }

    private Page send(String method, String path, Map<String, ?> query, Map<String, UploadedFile> files) {
        var fields = fields(query);
        var encoded = encoded(fields);
        var hasBody = !method.equals("GET") && !method.equals("DELETE");
        var uri = base.resolve(hasBody || encoded.isEmpty() ? path : path + '?' + encoded);
        var own = isOwn(uri);
        var request = HttpRequest.newBuilder(uri);
        if (own) {
            headers.forEach(request::setHeader);
        }

        if (!hasBody) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else if (files.isEmpty()) {
            request.method(method, HttpRequest.BodyPublishers.ofString(encoded)).setHeader("Content-Type", "application/x-www-form-urlencoded");
        } else {
            var boundary = "story-" + UUID.randomUUID();
            request.method(method, HttpRequest.BodyPublishers.ofByteArrays(multipart(boundary, fields, files)))
                    .setHeader("Content-Type", "multipart/form-data; boundary=" + boundary);
        }

        try {
            var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (log != null) {
                log.add(method, path, fields, files, response, own);
            }

            return new Page(
                    response.statusCode(),
                    path.startsWith(place + '/') ? path.substring(place.length()) : path,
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

    /** Whether it is at the application: a link may lead to any server, and the headers may have what signs the user in. */
    private boolean isOwn(URI uri) {
        return base.getScheme().equalsIgnoreCase(uri.getScheme()) && base.getHost().equalsIgnoreCase(uri.getHost()) && port(base) == port(uri);
    }

    private static int port(URI uri) {
        return uri.getPort() >= 0 ? uri.getPort() : uri.getScheme().equalsIgnoreCase("https") ? 443 : 80;
    }

    /** The request the link of a step makes, with the query of the story over the fields of the page. */
    private Affordance request(LinkStep step, Page current) {
        var link = current.isJson() ? hal(step.rel(), current) : html(step.rel(), current);
        if (link == null) {
            throw new AssertionError("%s offers no rel:%s:%n%s".formatted(current.path(), step.rel(),
                    records.body(current.code(), current.contentType(), current.view())));
        }

        var href = Href.parse(link.href());
        var query = new LinkedHashMap<>(link.fields());
        query.putAll(href.query());
        query.putAll(step.query());

        return new Affordance(link.method(), href.path(), query);
    }

    private static List<byte[]> multipart(String boundary, List<Field> fields, Map<String, UploadedFile> files) {
        var parts = new ArrayList<byte[]>();
        fields.forEach(field -> parts.add(utf8("--%s\r\nContent-Disposition: form-data; name=\"%s\"\r\n\r\n%s\r\n"
                .formatted(boundary, quoted(field.name()), field.value()))));
        files.forEach((name, file) -> {
            parts.add(utf8("--%s\r\nContent-Disposition: form-data; name=\"%s\"; filename=\"%s\"\r\nContent-Type: %s\r\n\r\n"
                    .formatted(boundary, quoted(name), quoted(file.fileName()), file.mediaType())));
            parts.add(file.content());
            parts.add(utf8("\r\n"));
        });
        parts.add(utf8("--" + boundary + "--\r\n"));

        return parts;
    }

    /** A name in a multipart header, escaped as a browser does. */
    private static String quoted(String name) {
        return name.replace("\"", "%22").replace("\r", "%0D").replace("\n", "%0A");
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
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
            throw new AssertionError("%s answered %d with the Location %s; a link follows only a path".formatted(page.path(), page.code(), location == null ? null : records.urls(location)));
        }

        var href = Href.parse(location);
        var located = send("GET", href.path(), href.query(), Map.of());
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

    /**
     * What a browser sends on Enter: the first submit button, and every field with a value the page has filled in. A
     * field that is empty on the page is for the query of the story.
     */
    private static Map<String, Object> fields(Element form) {
        var fields = new ArrayList<Field>();
        var submitted = false;
        for (var control : form.select("input, button, select, textarea")) {
            var type = control.attr("type").toLowerCase(Locale.ROOT);
            var submits = control.nameIs("button") ? !type.equals("button") && !type.equals("reset") : type.equals("submit") || type.equals("image");
            if (submits && submitted || !submits && !type.equals("hidden") && !isFilledIn(control, type)) {
                continue;
            }

            submitted |= submits;
            if (!type.equals("image") && !control.attr("name").isEmpty() && !control.hasAttr("disabled")) {
                fields.add(new Field(control.attr("name"), value(control, type)));
            }
        }

        return query(encoded(fields));
    }

    /** By the rules of a resource URI: a name that is there twice is a list. */
    private static Map<String, Object> query(String query) {
        return AppUri.parse("app://self/?" + query).query();
    }

    private static boolean isFilledIn(Element control, String type) {
        return switch (type) {
            case "button", "reset", "file" -> false;
            case "checkbox", "radio" -> control.hasAttr("checked");
            default -> !control.nameIs("button") && !value(control, type).isEmpty();
        };
    }

    private static String value(Element control, String type) {
        if (control.nameIs("select")) {
            var chosen = control.selectFirst("option[selected]");

            return chosen == null ? "" : chosen.hasAttr("value") ? chosen.attr("value") : chosen.text();
        }

        if (control.nameIs("textarea")) {
            return control.wholeText().replaceFirst("^\\n", "");
        }

        return type.equals("checkbox") || type.equals("radio") ? control.hasAttr("value") ? control.attr("value") : "on" : control.attr("value");
    }

    /** A path and its query, without the fragment, which names a part of the page. */
    private record Href(String path, Map<String, Object> query) {
        static Href parse(String href) {
            var parts = href.split("#", 2)[0].split("\\?", 2);

            return new Href(parts[0], parts.length == 2 ? HttpStoryRunner.query(parts[1]) : Map.of());
        }
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
