package bear.resource.story;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * One row of {@code Stories.php}: the links to follow and the state they have to end in.
 *
 * @param files the files that go with the first POST, by the name of the field
 * @param actor who signs in, for an application with a login
 * @param apiOnly the pages do not offer a link of this story
 * @param screen what stands on the page the story ends in, each a whole line of the words of the Story Docs, or several
 *     lines that follow each other. For an application whose stories are followed on its pages alone: the {@code body} is
 *     compared with a resource or an API
 */
public record Story(
        String name,
        String uri,
        int code,
        String path,
        @Nullable Map<String, Object> body,
        @Nullable Map<String, String> files,
        @Nullable String description,
        @Nullable List<String> flow,
        @Nullable Map<String, String> notes,
        @Nullable Integer actor,
        boolean apiOnly,
        @Nullable List<String> screen) {
    public Story {
        body = body == null ? Map.of() : body;
        files = files == null ? Map.of() : files;
        flow = flow == null ? List.of() : flow;
        notes = notes == null ? Map.of() : notes;
        screen = screen == null ? List.of() : screen;
    }

    /** Reads the rows {@code tools/export-stories.php} writes. */
    public static List<Story> load(String resource) {
        try (var rows = Story.class.getResourceAsStream(resource)) {
            if (rows == null) {
                throw new IllegalArgumentException("No " + resource);
            }

            return of(new String(rows.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static List<Story> of(String json) {
        // A row says apiOnly only when it is
        return JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).build().readValue(json, new TypeReference<List<Story>>() {
        });
    }

    /** The name of the golden, as BEAR.DevTools gives it. */
    public String slug() {
        return slug(name);
    }

    static String slug(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+", "-").replaceAll("^-|-$", "");
    }

    @Override
    public String toString() {
        return name;
    }
}
