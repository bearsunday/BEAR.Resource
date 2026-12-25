package bear.resource.openapi;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import tools.jackson.databind.JsonNode;

/** A filter for a test: tells where the answers of the application are not what its document says. */
public final class FitsOpenApi extends OncePerRequestFilter {
    private static final String DOCUMENT = "https://example.com/openapi.json";

    private final ObjectProvider<OpenApiEndpoint> endpoint;
    private final List<String> broken = new CopyOnWriteArrayList<>();
    private final Set<String> seen = new ConcurrentSkipListSet<>();

    public FitsOpenApi(ObjectProvider<OpenApiEndpoint> endpoint) {
        this.endpoint = endpoint;
    }

    public List<String> broken() {
        return broken;
    }

    /** The answers so far, such as {@code getTodo 2XX}. */
    public Set<String> seen() {
        return seen;
    }

    public JsonNode document() {
        return endpoint.getObject().openApi();
    }

    /** The pages, beside the API, are not in the document. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(document().at("/servers/0/url").asString().replaceFirst("/$", "") + "/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        var answer = new ContentCachingResponseWrapper(response);
        chain.doFilter(request, answer);
        var reason = reasonBroken(request, answer);
        if (reason != null) {
            broken.add(request.getMethod() + " " + request.getRequestURI() + " " + answer.getStatus() + ": " + reason);
        }

        answer.copyBodyToResponse();
    }

    private @Nullable String reasonBroken(HttpServletRequest request, ContentCachingResponseWrapper answer) {
        var method = request.getMethod().toLowerCase(Locale.ROOT);
        var path = path(request);
        var operation = document().path("paths").path(path).path(method);
        if (operation.isMissingNode()) {
            return answer.getStatus() == 404 || answer.getStatus() == 405 || request.getRequestURI().equals("/openapi.json") ? null : "not in the document";
        }

        var code = code(operation.path("responses"), answer.getStatus());
        if (code.equals("default") && answer.getStatus() < 400) {
            return "a success that the document does not have";
        }

        seen.add(operation.path("operationId").asString() + " " + code);
        var content = operation.path("responses").path(code).path("content");
        var body = answer.getContentAsByteArray();
        if (body.length == 0) {
            return null;
        }

        if (content.has("*/*")) {
            return null;
        }

        var type = MediaType.parseMediaType(answer.getContentType()).removeQualityValue();
        var name = type.getType() + "/" + type.getSubtype();
        if (!content.has(name)) {
            return "a body of " + name + " that the document does not have for " + code;
        }

        var errors = validate("#/paths/" + escaped(path) + "/" + method + "/responses/" + code
                + "/content/" + escaped(name) + "/schema", new String(body, UTF_8));

        return errors.isEmpty() ? null : errors + " in " + new String(body, UTF_8);
    }

    /** Below the server of the document, as {@code /api}. */
    private String path(HttpServletRequest request) {
        var server = document().at("/servers/0/url").asString().replaceFirst("/$", "");
        var uri = request.getRequestURI();

        return uri.startsWith(server + "/") ? uri.substring(server.length()) : uri;
    }

    private static String code(JsonNode answers, int status) {
        for (var code : List.of(String.valueOf(status), status / 100 + "XX")) {
            if (answers.has(code)) {
                return code;
            }
        }

        return "default";
    }

    private static String escaped(String name) {
        return name.replace("~", "~0").replace("/", "~1");
    }

    /** @param pointer where the schema is in the document, such as {@code #/components/schemas/todo} */
    public List<Error> validate(String pointer, String json) {
        var registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12,
                builder -> builder.schemas(Map.of(DOCUMENT, document().toString())));

        return new ArrayList<>(registry.getSchema("{\"$ref\": \"" + DOCUMENT + pointer + "\"}")
                .validate(json, InputFormat.JSON, context -> context.executionConfig(config -> config.formatAssertionsEnabled(true))));
    }

    /** What of the document is not OpenAPI 3.1. */
    public List<Error> validateDocument() throws IOException {
        try (var schema = FitsOpenApi.class.getResourceAsStream("/openapi-3.1.schema.json")) {
            var errors = new ArrayList<>(SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                    .getSchema(new String(schema.readAllBytes(), UTF_8)).validate(document().toString(), InputFormat.JSON));
            // The schema of OpenAPI leaves the schemas in the document to JSON Schema
            var dialect = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                    .getSchema("{\"$ref\": \"https://json-schema.org/draft/2020-12/schema\"}");
            for (var component : document().path("components").path("schemas")) {
                errors.addAll(dialect.validate(component.toString(), InputFormat.JSON));
            }

            return errors;
        }
    }

    /** Every reference and every operation a link names, that is not in the document. */
    public List<String> dangling() {
        var ids = new ArrayList<String>();
        document().path("paths").forEach(path -> path.forEach(operation -> ids.add(operation.path("operationId").asString())));
        var dangling = new ArrayList<String>();
        document().findValuesAsString("$ref").stream()
                .filter(reference -> !reference.startsWith("#/") || document().at(reference.substring(1)).isMissingNode()).forEach(dangling::add);
        for (var links : document().findValues("links")) {
            links.forEach(link -> {
                if (!ids.contains(link.path("operationId").asString())) {
                    dangling.add(link.toString());
                }
            });
        }

        if (ids.stream().distinct().count() != ids.size()) {
            dangling.add("the same operationId twice in " + ids);
        }

        return dangling;
    }
}
