package bear.resource.openapi;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** The codes the API answered with while the stories ran, from the logs they leave in {@code target/story/http}. */
final class StoryCodes {
    private static final Pattern EXCHANGE = Pattern.compile("(?ms)^curl -s -i (?:(?!\n\nHTTP/).)*'https?://[^/']+(/[^?']*)[^']*'\n\nHTTP/\\S+ (\\d{3})");
    private static final Pattern METHOD = Pattern.compile(" -X '([A-Z]+)' ");

    /** By the method and the path, such as {@code GET /todo}, each code with the stories that saw it. */
    private final Map<String, SortedMap<Integer, SortedSet<String>>> codes = new HashMap<>();

    /**
     * @param place the path the resources are below
     */
    static StoryCodes read(Path stories, String place) {
        var codes = new StoryCodes();
        var logs = stories.resolve("http");
        if (!Files.isDirectory(logs)) {
            return codes;
        }

        try (var files = Files.list(logs)) {
            for (var file : files.toList()) {
                codes.add(file.getFileName().toString().replaceFirst("\\.log$", ""), Files.readString(file), place);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        return codes;
    }

    private void add(String story, String log, String place) {
        EXCHANGE.matcher(log).results().forEach(exchange -> {
            var method = METHOD.matcher(exchange.group());
            var path = URI.create(exchange.group(1)).getPath();
            var operation = (method.find() ? method.group(1) : "GET") + " " + (path.startsWith(place + "/") ? path.substring(place.length()) : path);
            codes.computeIfAbsent(operation, it -> new TreeMap<>()).computeIfAbsent(Integer.valueOf(exchange.group(2)), it -> new TreeSet<>()).add(story);
        });
    }

    /** Without the faults of the server: nobody is to count on one. */
    SortedMap<Integer, SortedSet<String>> of(String method, String path) {
        return codes.getOrDefault(method + " " + path, new TreeMap<>()).headMap(500);
    }
}
