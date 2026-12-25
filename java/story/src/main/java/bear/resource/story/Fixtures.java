package bear.resource.story;

import bear.resource.UploadedFile;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Reads the goldens and the files of stories from the classpath. */
final class Fixtures {
    private static final Map<String, String> MEDIA_TYPES = Map.of(
            "pdf", "application/pdf",
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "gif", "image/gif",
            "webp", "image/webp",
            "csv", "text/csv",
            "txt", "text/plain");

    private Fixtures() {
    }

    /** The files of a story: {@code tests/fixtures/receipt.pdf} of the row is {@code <dir>/fixtures/receipt.pdf}. */
    static Map<String, UploadedFile> files(Story story, String dir) {
        var files = new LinkedHashMap<String, UploadedFile>();
        story.files().forEach((field, path) -> {
            var name = path.substring(path.lastIndexOf('/') + 1);
            var extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            files.put(field, new UploadedFile(
                    name,
                    MEDIA_TYPES.getOrDefault(extension, "application/octet-stream"),
                    read(dir + '/' + (path.startsWith("tests/") ? path.substring("tests/".length()) : path))));
        });

        return files;
    }

    static byte[] read(String resource) {
        var content = find(resource);
        if (content == null) {
            throw new AssertionError("No " + resource);
        }

        return content;
    }

    static byte @Nullable [] find(String resource) {
        try (var stream = Fixtures.class.getResourceAsStream(resource)) {
            if (stream != null) {
                return stream.readAllBytes();
            }

            var listed = listed(resource);

            return listed == null ? null : Files.readAllBytes(listed);
        } catch (IOException | URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The file as its directory lists it.
     *
     * <p>Without a UTF-8 locale Java cannot open a file by a Japanese name, but it can open the one it is given.
     */
    private static @Nullable Path listed(String resource) throws IOException, URISyntaxException {
        var slash = resource.lastIndexOf('/');
        var dir = Fixtures.class.getResource(resource.substring(0, slash));
        if (dir == null || !dir.getProtocol().equals("file")) {
            return null;
        }

        try (var paths = Files.list(Path.of(dir.toURI()))) {
            return paths.filter(path -> {
                var uri = path.toUri().getRawPath();

                return URLDecoder.decode(uri.substring(uri.lastIndexOf('/') + 1).replace("+", "%2B"), StandardCharsets.UTF_8)
                        .equals(resource.substring(slash + 1));
            }).findFirst().orElse(null);
        }
    }
}
