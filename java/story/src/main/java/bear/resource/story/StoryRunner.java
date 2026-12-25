package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.ParameterConverter;
import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/** Follows a story as its user does and compares the end and the way there. */
public final class StoryRunner {
    private final SemanticLog log = new SemanticLog();
    private final ResourceClient client;

    public StoryRunner(ResourceRegistry registry, ParameterConverter converter) {
        this.client = new ResourceClient(registry, converter, log, ResourceClient.LinkPolicy.DECLARED);
    }

    /**
     * @param goldenDir the classpath directory of the approved trees
     *
     * @return the body the story ended in, as JSON
     */
    public String run(Story story, String goldenDir) {
        var response = client.get(story.uri());
        var body = JsonMapper.shared().writeValueAsString(response.content());

        assertThat(response.code()).as("code").isEqualTo(story.code());
        assertThat(response.uri().path()).as("path").isEqualTo(story.path());
        var values = JsonMapper.shared().readValue(body, Object.class);
        story.body().forEach((key, expected) -> assertThat(at(values, key)).as(key).isEqualTo(expected));
        assertThat(Stree.render(log.flush())).as("golden").isEqualTo(golden(goldenDir + '/' + story.slug() + ".stree.txt"));

        return body;
    }

    /** The value a key such as {@code todos.17.done} names. */
    private static @org.jspecify.annotations.Nullable Object at(Object body, String key) {
        Object value = body;
        for (var name : key.split("\\.")) {
            if (value instanceof List<?> list) {
                value = list.get(Integer.parseInt(name));
            } else {
                assertThat(value).as(key).isInstanceOf(Map.class);
                assertThat(((Map<?, ?>) value).containsKey(name)).as(key + " is in the body").isTrue();
                value = ((Map<?, ?>) value).get(name);
            }
        }

        return value;
    }

    private static String golden(String resource) {
        try (var golden = StoryRunner.class.getResourceAsStream(resource)) {
            assertThat(golden).as(resource).isNotNull();

            return new String(golden.readAllBytes(), StandardCharsets.UTF_8).stripTrailing();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
