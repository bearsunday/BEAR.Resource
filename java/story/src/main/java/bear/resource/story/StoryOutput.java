package bear.resource.story;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * What a run of the stories leaves in {@code target/story} for {@link StoryDocs}: the logs, the trees that are not the
 * approved ones, whether each story passed, and where the application is not what the design says.
 */
final class StoryOutput {
    static final Path DIR = Path.of("target/story");
    static final String RESULTS = "results";
    static final String RECEIVED = "received";
    static final String CONTRACT = "contract.json";

    /** What this run has started: a file of an earlier run is not added to. */
    static final Set<Path> STARTED = ConcurrentHashMap.newKeySet();

    private StoryOutput() {
    }

    /**
     * Runs a story and keeps how it went. A story that several tests run in the same way failed when one of them did.
     *
     * @param way the resources, or what the server answers with
     */
    static <T> T recorded(Story story, String way, Supplier<T> run) {
        var file = DIR.resolve(RESULTS).resolve(story.slug() + '.' + way + ".txt");
        if (STARTED.add(file)) {
            write(file, "");
        }

        try {
            return run.get();
        } catch (AssertionError | RuntimeException e) {
            try {
                Files.writeString(file, String.valueOf(e.getMessage()).strip() + '\n', StandardOpenOption.APPEND);
            } catch (IOException io) {
                e.addSuppressed(io);
            }

            throw e;
        }
    }

    /** Keeps the tree that is not the approved one for the reader to accept, or removes the one that no longer is. */
    static void received(Story story, String tree, boolean approved) {
        var file = DIR.resolve(RECEIVED).resolve(story.slug() + ".stree.txt");
        if (!approved) {
            STARTED.add(file);
            write(file, tree);
        } else if (STARTED.add(file)) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    static void log(Story story, String way, String log) {
        write(DIR.resolve(way).resolve(story.slug() + ".log"), log);
    }

    static void write(Path file, String text) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
