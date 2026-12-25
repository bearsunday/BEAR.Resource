package bear.resource.story;

import bear.resource.UploadedFile;
import java.net.URI;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The requests of a story over HTTP in the format of BEAR.DevTools' {@code HttpResource}: the curl command, the status,
 * the headers and the body.
 *
 * <p>What differs in every run is left out, so that two logs differ only where the application does: the port, the date
 * and the values that name a session.
 */
final class HttpLog {
    private static final Set<String> UNTOLD = Set.of("date", "content-length", "transfer-encoding");
    private static final String HOST = "http://localhost:8080";
    private static final Pattern SECRET = Pattern.compile("auth|token|key|secret|cookie|session|passw|csrf", Pattern.CASE_INSENSITIVE);
    private static final Pattern SECRET_INPUT = Pattern.compile(
            "(<input[^>]*name=\"[^\"]*(?:token|csrf|secret|passw)[^\"]*\"[^>]*value=\")[^\"]*", Pattern.CASE_INSENSITIVE);
    private static final String HIDDEN = "***";

    private static final Pattern NEXT_REQUEST = Pattern.compile("\n\n(?=curl -s -i )");
    private static final Pattern STATUS = Pattern.compile("(?m)^HTTP/\\S+ (\\d{3}).*$");
    private static final Pattern URL = Pattern.compile("'(https?://[^']*)'");
    private static final Pattern METHOD = Pattern.compile(" -X '([A-Z]+)' ");

    private final Map<String, String> headers;
    private final StringBuilder text = new StringBuilder();

    /** @param headers sent with every request */
    HttpLog(Map<String, String> headers) {
        this.headers = new TreeMap<>(headers);
    }

    /** A request of a log and its response, whose header names are in lower case. */
    record Exchange(String method, URI uri, int code, Map<String, String> headers, String body) {
        boolean isHtml() {
            return headers.getOrDefault("content-type", "").toLowerCase(Locale.ROOT).startsWith("text/html");
        }

        /** Whether the next request is the runner's, which reads the Location, and not a step of the story. */
        boolean leadsTo(Exchange next) {
            var location = headers.get("location");

            return (code == 303 || code == 201 || code == 301 || code == 302) && location != null && next.method().equals("GET")
                    && URI.create(location).getRawPath().equals(next.uri().getRawPath());
        }
    }

    void add(String method, String path, List<HttpStoryRunner.Field> fields, Map<String, UploadedFile> files, HttpResponse<String> response) {
        text.append("curl -s -i");
        headers.forEach((name, value) -> argument("-H", name + ": " + (SECRET.matcher(name).find() ? HIDDEN : value)));
        if (!method.equals("GET")) {
            argument("-X", method);
        }

        var inUrl = method.equals("GET") || method.equals("DELETE");
        if (!inUrl) {
            fields.forEach(field -> argument(files.isEmpty() ? "--data-urlencode" : "--form-string",
                    field.name() + '=' + (SECRET.matcher(field.name()).find() ? HIDDEN : field.value())));
            files.forEach((name, file) -> argument("-F", name + "=@" + file.fileName()));
        }

        var rawQuery = response.request().uri().getRawQuery();
        text.append(' ').append(quoted(HOST + path + (inUrl && rawQuery != null ? '?' + rawQuery : ""))).append("\n\n");
        text.append("HTTP/1.1 ").append(response.statusCode()).append('\n');
        response.headers().map().forEach((name, values) -> {
            // How the body was sent is not what the application does
            if (!UNTOLD.contains(name.toLowerCase(Locale.ROOT))) {
                values.forEach(value -> text.append(name).append(": ").append(header(name, value)).append('\n'));
            }
        });
        text.append('\n').append(body(response)).append("\n\n");
    }

    String text() {
        return text.toString();
    }

    private void argument(String option, String value) {
        text.append(' ').append(option).append(' ').append(quoted(value));
    }

    private static String quoted(String value) {
        return '\'' + value.replace("'", "'\\''") + '\'';
    }

    private static String header(String name, String value) {
        if (name.equalsIgnoreCase("Set-Cookie")) {
            return value.replaceFirst("=[^;]*", "=" + HIDDEN);
        }

        return name.equalsIgnoreCase("Location") ? value.replaceFirst("^http://localhost:\\d+(?=/)", HOST) : value;
    }

    private static String body(HttpResponse<String> response) {
        var type = response.headers().firstValue("Content-Type").orElse("text/plain").toLowerCase(Locale.ROOT);
        if (!type.startsWith("text/") && !type.contains("json") && !type.contains("xml")) {
            return "(" + response.headers().firstValue("Content-Length").map(length -> length + " bytes of ").orElse("") + type + ")";
        }

        if (type.contains("json") && !response.body().isBlank()) {
            // An item a line, so that a difference is the item and not the whole body
            var json = JsonMapper.shared();
            var writer = json.writerWithDefaultPrettyPrinter();

            // The items of a refusal are usually a Map.of, whose order is another one in every run
            return response.statusCode() < 400
                    ? writer.writeValueAsString(json.readTree(response.body()))
                    : writer.with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).writeValueAsString(json.readValue(response.body(), Object.class));
        }

        return SECRET_INPUT.matcher(response.body().replace("\r\n", "\n").stripTrailing()).replaceAll("$1" + HIDDEN);
    }

    static List<Exchange> read(String log) {
        var exchanges = new ArrayList<Exchange>();
        for (var block : NEXT_REQUEST.split(log)) {
            var status = STATUS.matcher(block);
            if (!status.find()) {
                continue;
            }

            var command = block.substring(0, status.start());
            var url = URL.matcher(command).results().reduce((first, last) -> last).orElseThrow().group(1);
            var method = METHOD.matcher(command);
            var parts = block.substring(status.end()).split("\n\n", 2);
            var headers = new TreeMap<String, String>();
            for (var line : parts[0].strip().split("\n")) {
                var colon = line.indexOf(':');
                if (colon > 0) {
                    headers.put(line.substring(0, colon).toLowerCase(Locale.ROOT), line.substring(colon + 1).strip());
                }
            }

            exchanges.add(new Exchange(method.find() ? method.group(1) : "GET", URI.create(url),
                    Integer.parseInt(status.group(1)), headers, parts.length == 2 ? parts[1].strip() : ""));
        }

        return exchanges;
    }
}
