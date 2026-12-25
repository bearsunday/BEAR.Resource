package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.json.JsonMapper;

/** Follows a story as its user does and compares the end and the way there. */
public final class StoryRunner {
    private final SemanticLog log = new SemanticLog();
    private final ResourceClient client;

    /** @param options those of the application; the story follows links as its user does whatever they say */
    public StoryRunner(ResourceRegistry registry, ResourceClient.Options options) {
        this.client = new ResourceClient(registry, options.declared(log));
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
        BodyAssert.assertBody(body, story.body());
        assertThat(Stree.render(log.flush())).as("golden").isEqualTo(golden(goldenDir + '/' + story.slug() + ".stree.txt"));

        return body;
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
