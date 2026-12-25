package bear.resource.story;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Renders a semantic log with the PHP {@code stree}, which rendered the goldens. Java has no renderer of its own to be wrong with. */
public final class Stree {
    private static final String HOME = "tools/stree/vendor";

    private Stree() {
    }

    public static String render(String semanticLog) {
        var vendor = vendor();
        try {
            var file = Files.createTempFile("story", ".json");
            try {
                Files.writeString(file, semanticLog);
                var process = new ProcessBuilder(
                        "php", vendor.resolve("bin/stree").toString(), "--full", "--snapshot", "--lines=0",
                        "--schema-dir=" + vendor.resolve("bear/event-sourcing/docs/schemas"), file.toString())
                        .redirectErrorStream(true).start();
                process.getOutputStream().close();
                var tree = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                if (process.waitFor() != 0) {
                    throw new IllegalStateException("stree failed: " + tree);
                }

                return tree.stripTrailing();
            } finally {
                Files.delete(file);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot run stree with php", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static Path vendor() {
        for (var dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            if (Files.exists(dir.resolve(HOME).resolve("bin/stree"))) {
                return dir.resolve(HOME);
            }
        }

        throw new IllegalStateException("No " + HOME + ". Run `composer install -d tools/stree`.");
    }
}
