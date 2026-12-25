package bear.resource.story;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the Story Docs: every rule with the stories that check it, and every story with the screens it went through.
 *
 * <p>It reads what the last run of the tests left in {@code target/story} and runs no story itself, so it says nothing the
 * tests did not do. It writes Markdown to keep in Git, the same to the letter as long as the application does the same, so
 * that what changed is read as the difference; and HTML for a browser, with a picture of each screen and the logs.
 */
public final class StoryDocs {
    private static final Map<String, String> OPTIONS = Map.of(
            "stories", "src/test/resources/kata/stories.json",
            "golden", "src/test/resources/kata/golden",
            "rules", "src/test/resources/stories.md",
            "alps", "src/test/resources/alps.json",
            "public", "src/main/resources/static",
            "out", "docs/stories",
            "node", "node");
    private static final String TREE = ".stree.txt";

    private final Map<String, String> options;

    private StoryDocs(Map<String, String> options) {
        this.options = options;
    }

    /** @param args {@code --name=value} for the options above; {@code --node=} takes no pictures */
    public static void main(String... args) {
        var options = new LinkedHashMap<>(OPTIONS);
        for (var arg : args) {
            var option = arg.replaceFirst("^--", "").split("=", 2);
            if (!arg.startsWith("--") || option.length < 2 || !OPTIONS.containsKey(option[0])) {
                throw new IllegalArgumentException("Unknown option: " + arg + ". There are " + OPTIONS.keySet().stream().sorted().toList());
            }

            options.put(option[0], option[1]);
        }

        new StoryDocs(options).write();
    }

    /** The stories of an application that does not take its goldens from a kata are beside its rules. */
    private Path path(String option) {
        var path = Path.of(options.get(option));

        return option.equals("stories") && !Files.exists(path) ? path("rules").resolveSibling("stories.json") : path;
    }

    private void write() {
        var stories = Story.of(read(path("stories")));
        var rules = Rules.parse(read(path("rules")));
        var broken = rules.broken(stories);
        if (!broken.isEmpty()) {
            throw new IllegalStateException(path("rules") + " names what is not there:\n  " + String.join("\n  ", broken));
        }

        var alps = new AlpsProfile(read(path("alps")));
        var states = new LinkedHashMap<String, String>();
        for (var story : stories) {
            StoryReport.states(log("html", story), alps).forEach(states::putIfAbsent);
        }

        var reports = new ArrayList<StoryReport>();
        for (var story : stories) {
            var received = read(StoryOutput.DIR.resolve(StoryOutput.RECEIVED).resolve(story.slug() + TREE));
            var tree = received.isEmpty() ? read(path("golden").resolve(story.slug() + TREE)) : received;
            reports.add(StoryReport.of(story, rules.of(story), failures(story), isCompared(story), tree, log("http", story), log("html", story), states));
        }

        var differences = AlpsContract.Told.read(read(StoryOutput.DIR.resolve(StoryOutput.CONTRACT)));
        var out = path("out");
        clear(out);
        var pages = new StoryPages(rules, reports, alps, differences, false);
        pages.render().forEach((name, page) -> StoryOutput.write(out.resolve(name + ".md"), page.markdown()));
        takePictures(reports, out);
        var css = resource("story-docs.css");
        new StoryPages(rules, reports, alps, differences, true).render().forEach((name, page) -> StoryOutput.write(
                out.resolve(name + ".html"), Html.page(page.title(), rules.japanese() ? "ja" : "en", css, page.markdown())));
        System.out.println(pages.summary());
        System.out.println(out.resolve("index.html").toAbsolutePath());
    }

    /** @return what went wrong, nothing when the story passed, or null when no test ran it */
    private static @Nullable String failures(Story story) {
        @Nullable String failures = null;
        for (var way : List.of("resource", "http", "html")) {
            var file = result(story, way);
            if (Files.exists(file)) {
                var failure = read(file).strip();
                failures = (failures == null ? "" : failures) + (failure.isEmpty() ? "" : way + ": " + failure + '\n');
            }
        }

        return failures;
    }

    private static boolean isCompared(Story story) {
        return Files.exists(result(story, "resource")) || Files.exists(result(story, "http"));
    }

    private static Path result(Story story, String way) {
        return StoryOutput.DIR.resolve(StoryOutput.RESULTS).resolve(story.slug() + '.' + way + ".txt");
    }

    private static String log(String way, Story story) {
        return read(StoryOutput.DIR.resolve(way).resolve(story.slug() + ".log"));
    }

    private void takePictures(List<StoryReport> reports, Path out) {
        var screens = new ArrayList<Map<String, String>>();
        for (var report : reports) {
            for (var screen : report.screens()) {
                var html = StoryOutput.DIR.resolve("pages").resolve(report.slug()).resolve(screen.file().replace(".png", ".html"));
                StoryOutput.write(html, screen.html());
                screens.add(Map.of(
                        "uri", screen.uri(),
                        "html", html.toString(),
                        "png", out.resolve(StoryPages.SCREENS).resolve(report.slug()).resolve(screen.file()).toString()));
            }
        }

        if (screens.isEmpty() || options.get("node").isEmpty()) {
            return;
        }

        var script = StoryOutput.DIR.resolve("story-screens.cjs");
        var job = StoryOutput.DIR.resolve("screens.json");
        StoryOutput.write(script, resource("story-screens.cjs"));
        StoryOutput.write(job, JsonMapper.shared().writeValueAsString(Map.of("publicDir", options.get("public"), "screens", screens)));
        try {
            if (new ProcessBuilder(options.get("node"), script.toString(), job.toString()).inheritIO().start().waitFor() == 0) {
                return;
            }
        } catch (IOException e) {
            System.err.println(e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.err.println("No pictures of the screens were taken; the pages have their words. They need Node.js and `npm install playwright`.");
    }

    /** Removes the pages and the pictures of an earlier run, and nothing else that is in the directory. */
    private static void clear(Path out) {
        if (!Files.isDirectory(out)) {
            return;
        }

        for (var file : list(out)) {
            if (file.toString().endsWith(".md") && read(file).contains(StoryPages.MARK)) {
                delete(file);
                delete(out.resolve(file.getFileName().toString().replaceFirst("md$", "html")));
            }
        }

        delete(out.resolve(StoryPages.SCREENS));
    }

    private static String read(Path file) {
        try {
            return Files.exists(file) ? Files.readString(file) : "";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Path> list(Path dir) {
        try (var files = Files.list(dir)) {
            return files.toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete(Path path) {
        if (Files.isDirectory(path)) {
            list(path).forEach(StoryDocs::delete);
        }

        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String resource(String name) {
        try (var resource = StoryDocs.class.getResourceAsStream(name)) {
            if (resource == null) {
                throw new IllegalStateException("No " + name);
            }

            return new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
