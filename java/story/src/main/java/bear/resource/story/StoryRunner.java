package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Download;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import java.nio.charset.StandardCharsets;
import java.util.Map;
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
     * @param goldenDir the classpath directory of the approved trees; the files a story sends are beside it
     *
     * @return the body the story ended in, as JSON, or nothing when it is a download
     */
    public String run(Story story, String goldenDir) {
        var response = client.request(Method.GET, story.uri(), Map.of(), Fixtures.files(story, goldenDir.substring(0, goldenDir.lastIndexOf('/'))));
        var body = response.content() instanceof Download ? "" : JsonMapper.shared().writeValueAsString(response.content());

        assertThat(response.code()).as("code").isEqualTo(story.code());
        assertThat(response.uri().path()).as("path").isEqualTo(story.path());
        if (!body.isEmpty()) {
            BodyAssert.assertBody(body, story.body());
        }

        assertThat(Stree.render(log.flush())).as("golden").isEqualTo(new String(Fixtures.read(goldenDir + '/' + story.slug() + ".stree.txt"), StandardCharsets.UTF_8).stripTrailing());

        return body;
    }
}
