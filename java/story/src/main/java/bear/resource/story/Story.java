package bear.resource.story;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** One row of {@code Stories.php}: the links to follow and the state they have to end in. */
public record Story(String name, String uri, int code, String path, Map<String, Object> body, String description, String flow) {
    /** Reads the rows {@code tools/export-stories.php} writes. */
    public static List<Story> load(String resource) {
        try (InputStream rows = Story.class.getResourceAsStream(resource)) {
            if (rows == null) {
                throw new IllegalArgumentException("No " + resource);
            }

            return JsonMapper.shared().readValue(rows, new TypeReference<List<Story>>() {
            });
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The name of the golden, as BEAR.DevTools gives it. */
    public String slug() {
        return name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+", "-").replaceAll("^-|-$", "");
    }

    @Override
    public String toString() {
        return name;
    }
}
