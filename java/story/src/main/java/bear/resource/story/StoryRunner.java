package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Download;
import bear.resource.Method;
import bear.resource.ResourceClient;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.json.JsonMapper;

/** Follows a story as its user does and compares the end and the way there. */
public final class StoryRunner {
    private final ResourceClient client;
    private final Set<String> hidden;

    /** @param client that of the application; the story also follows the links that write */
    public StoryRunner(ResourceClient client) {
        this(client, Set.of());
    }

    /** @param hidden the names of the parameters whose values the trees do not have, as {@link SemanticLog} hides them */
    public StoryRunner(ResourceClient client, Set<String> hidden) {
        this.client = client;
        this.hidden = Set.copyOf(hidden);
    }

    /**
     * @param goldenDir the classpath directory of the approved trees; the files a story sends are beside it
     *
     * @return the body the story ended in, as JSON, or nothing when it is a download
     */
    public String run(Story story, String goldenDir) {
        return StoryOutput.recorded(story, "resource", () -> follow(story, goldenDir));
    }

    private String follow(Story story, String goldenDir) {
        // A log for each story: what one that failed left behind is not the start of the next
        var log = new SemanticLog(hidden);
        var response = client.followingWrites(log).request(
                Method.GET, story.uri(), Map.of(), Fixtures.files(story, goldenDir.substring(0, goldenDir.lastIndexOf('/'))));
        var body = response.content() instanceof Download ? "" : JsonMapper.shared().writeValueAsString(response.content());

        assertThat(response.code()).as("code").isEqualTo(story.code());
        assertThat(response.uri().path()).as("path").isEqualTo(story.path());
        if (!body.isEmpty()) {
            BodyAssert.assertBody(body, story.body(),
                    json -> new HttpLog(URI.create(HttpLog.HOST), Map.of(), hidden).body(response.code(), "application/json", json));
        }

        var tree = Stree.render(log.flush());
        var file = goldenDir + '/' + story.slug() + ".stree.txt";
        var approved = Fixtures.find(file);
        var golden = approved == null ? "" : new String(approved, StandardCharsets.UTF_8).stripTrailing();
        StoryOutput.received(story, tree, unindented(tree).equals(unindented(golden)));
        assertThat(unindented(tree)).as(approved == null ? "No " + file : "golden").isEqualTo(unindented(golden));

        return body;
    }

    /** Some versions of stree draw the branches before the second line of a value too, and some do not. */
    private static String unindented(String tree) {
        return tree.lines().map(line -> line.contains("── ") ? line : line.replaceFirst("^[│ ]+", "")).collect(Collectors.joining("\n"));
    }
}
