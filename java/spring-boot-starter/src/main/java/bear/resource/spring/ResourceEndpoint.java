package bear.resource.spring;

import bear.resource.AppUri;
import bear.resource.Download;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import bear.resource.UploadedFile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PushbackInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartRequest;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.JacksonIOException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Answers the paths of the resources over HTTP: {@code app} as HAL, {@code page} with a view. */
final class ResourceEndpoint {
    private static final MediaType HAL = MediaType.parseMediaType("application/hal+json");

    private final ResourceClient client;
    private final HalRenderer hal;
    private final PageRenderer pages;
    private final Places places;
    private final JsonMapper json;
    private final InputMessages messages;

    ResourceEndpoint(ResourceClient client, HalRenderer hal, PageRenderer pages, Places places, JsonMapper json, InputMessages messages) {
        this.client = client;
        this.hal = hal;
        this.pages = pages;
        this.places = places;
        this.json = json;
        this.messages = messages;
    }

    void map(ResourceRegistry registry, RequestMappingHandlerMapping mapping) {
        places.paths().forEach((scheme, place) -> map(scheme, place, registry, mapping));
    }

    private void map(String scheme, String place, ResourceRegistry registry, RequestMappingHandlerMapping mapping) {
        for (var entry : registry.entries()) {
            var uri = AppUri.parse(entry.uri());
            if (!Places.scheme(uri).equals(scheme)) {
                continue;
            }

            for (var method : entry.handlers().keySet()) {
                var info = RequestMappingInfo.paths(place + uri.path()).methods(RequestMethod.valueOf(method.name()))
                        .options(mapping.getBuilderConfiguration()).build();
                try {
                    var handler = Handler.class.getDeclaredMethod(scheme, HttpServletRequest.class, HttpServletResponse.class);
                    mapping.registerMapping(info, new Handler(this, method, uri), handler);
                } catch (NoSuchMethodException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }

    record Handler(ResourceEndpoint endpoint, Method method, AppUri uri) {
        ResponseEntity<Object> app(HttpServletRequest request, HttpServletResponse response) {
            return endpoint.app(method, uri, request);
        }

        Object page(HttpServletRequest request, HttpServletResponse response) {
            return endpoint.page(method, uri, request, response);
        }
    }

    private Response request(Method method, AppUri uri, HttpServletRequest request) {
        return client.request(method, uri.toString(), query(uri, request), files(request));
    }

    private ResponseEntity<Object> app(Method method, AppUri uri, HttpServletRequest request) {
        try {
            var response = request(method, uri, request);
            if (response.content() instanceof Download file) {
                return download(response, file);
            }

            var answer = ResponseEntity.status(response.code()).contentType(HAL);
            places.headers(response).forEach(answer::header);

            return response.content() == null && response.embedded().isEmpty() ? answer.build() : answer.body(hal.render(response));
        } catch (ResourceException e) {
            if (e.code() >= 500) {
                throw e;
            }

            return ResponseEntity.status(e.code()).contentType(HAL).body(problem(e));
        }
    }

    private Map<String, Object> problem(ResourceException e) {
        var problem = new LinkedHashMap<String, Object>();
        problem.put("message", String.valueOf(e.getMessage()));
        if (!e.errors().isEmpty()) {
            problem.put("errors", messages.of(e, LocaleContextHolder.getLocale()));
        }

        return problem;
    }

    private Object page(Method method, AppUri uri, HttpServletRequest request, HttpServletResponse http) {
        try {
            var response = request(method, uri, request);

            return response.content() instanceof Download file ? download(response, file) : pages.render(response, request, http);
        } catch (ResourceException e) {
            // The error page of Spring Boot, templates/error.html, shows it, with the errors from InputErrorAttributes
            throw e.code() >= 500 ? e : new ResponseStatusException(HttpStatusCode.valueOf(e.code()), e.getMessage(), e);
        }
    }

    private static Map<String, UploadedFile> files(HttpServletRequest request) {
        var files = new LinkedHashMap<String, UploadedFile>();
        if (request instanceof MultipartRequest multipart) {
            for (var file : multipart.getFileMap().values()) {
                // A browser sends a field no file was chosen for as an empty file without a name
                if (file.getOriginalFilename() != null && !file.getOriginalFilename().isEmpty()) {
                    try {
                        files.put(file.getName(), new UploadedFile(
                                file.getOriginalFilename(),
                                file.getContentType() == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : file.getContentType(),
                                file.getBytes()));
                    } catch (IOException e) {
                        throw new ResourceException(400, "The file " + file.getName() + " cannot be read", e);
                    }
                }
            }
        }

        return files;
    }

    /** The bytes of a file, saved and never shown: a page of someone else's making must not run as one of ours. */
    private ResponseEntity<Object> download(Response response, Download file) {
        var answer = ResponseEntity.status(response.code());
        places.headers(response).forEach(answer::header);

        return answer.contentType(mediaType(file))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.content());
    }

    /** What the sender of a file said it is may be no media type at all. */
    private static MediaType mediaType(Download file) {
        try {
            var type = MediaType.parseMediaType(file.mediaType());

            return type.isConcrete() ? type : MediaType.APPLICATION_OCTET_STREAM;
        } catch (InvalidMediaTypeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private static boolean isJson(HttpServletRequest request) {
        try {
            var type = request.getContentType() == null ? null : MediaType.parseMediaType(request.getContentType());

            return type != null && (MediaType.APPLICATION_JSON.isCompatibleWith(type) || type.getSubtype().endsWith("+json"));
        } catch (InvalidMediaTypeException e) {
            throw new ResourceException(400, "The Content-Type is not a media type", e);
        }
    }

    private static @Nullable String text(JsonNode value) {
        return value.isNull() ? null : value.isValueNode() ? legible(value.asString()) : value.toString();
    }

    /** No one can enter a NUL, and PostgreSQL would fail on it. */
    private static String legible(String text) {
        if (text.indexOf('\0') >= 0) {
            throw new ResourceException(400, "A text has a NUL character");
        }

        return text;
    }

    /** A browser sends the end of a line as CR LF, and counts it as one character for {@code maxlength}. */
    private static String entered(String value) {
        return legible(value.replace("\r\n", "\n"));
    }

    /** A list as a form gives it: an object in it is a row. */
    private static List<@Nullable Object> items(JsonNode array) {
        return array.valueStream().<@Nullable Object>map(item -> item.isObject() ? row(item) : text(item)).toList();
    }

    private static Map<String, @Nullable Object> row(JsonNode object) {
        var row = new LinkedHashMap<String, @Nullable Object>();
        object.properties().forEach(cell -> row.put(cell.getKey(), cell.getValue().isArray() ? items(cell.getValue()) : text(cell.getValue())));

        return row;
    }

    /** The query, the fields of a form and the fields of a JSON object. A null in the JSON is a field that was not sent. */
    private Map<String, @Nullable Object> query(AppUri uri, HttpServletRequest request) {
        var parameters = new LinkedHashMap<String, Object>();
        request.getParameterMap().forEach((name, values) -> parameters.put(
                name, values.length == 1 ? entered(values[0]) : Arrays.stream(values).map(ResourceEndpoint::entered).toList()));
        // By the names a list has, so that one in the JSON takes the place of the one in the query
        var query = new LinkedHashMap<String, @Nullable Object>(uri.withQuery(parameters).query());
        if (!isJson(request)) {
            return query;
        }

        try {
            var content = new PushbackInputStream(request.getInputStream());
            var first = content.read();
            if (first < 0) {
                return query;
            }

            content.unread(first);

            var body = json.reader().with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).readTree(content);
            if (!body.isObject()) {
                throw new ResourceException(400, "The body is not a JSON object");
            }

            for (Map.Entry<String, JsonNode> field : body.properties()) {
                if (!field.getValue().isNull()) {
                    query.put(field.getKey(), field.getValue().isArray()
                            ? items(field.getValue()) : text(field.getValue()));
                }
            }
        } catch (JacksonIOException e) {
            throw unreadable(e.getCause(), request);
        } catch (JacksonException e) {
            throw new ResourceException(400, "The body is not JSON", e);
        } catch (IOException e) {
            throw unreadable(e, request);
        }

        return query;
    }

    private static HttpMessageNotReadableException unreadable(IOException e, HttpServletRequest request) {
        return new HttpMessageNotReadableException("The body cannot be read", e, new ServletServerHttpRequest(request));
    }
}
