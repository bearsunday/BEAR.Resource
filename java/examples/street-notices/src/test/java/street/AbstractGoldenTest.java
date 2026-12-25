package street;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.AppUri;
import bear.resource.LinkStep;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.story.SemanticLog;
import bear.resource.story.Story;
import bear.resource.story.StoryRunner;
import bear.resource.story.Stree;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import street.web.ListParameters;
import tools.jackson.databind.json.JsonMapper;

/** The stories of the PHP application, with its goldens as they are. */
abstract class AbstractGoldenTest extends AbstractStreetTest {
    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private ListParameters lists;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    static List<Story> storiesOfPages() {
        return stories().stream().filter(story -> !story.apiOnly()).toList();
    }

    void followResources(Story story) {
        if (story.uri().contains("shopIds") || story.uri().contains("%0A")) {
            followListsAndLines(story);
        } else {
            new StoryRunner(registry, options).run(story, "/kata/golden");
        }
    }

    /**
     * What StoryRunner does, for the stories it cannot: it puts its log in the place of the observer that
     * {@link ListParameters} reads a list with, and it does not look past a difference between two versions of stree.
     */
    private void followListsAndLines(Story story) {
        var log = new SemanticLog();
        var user = new ResourceClient(registry, options.declared(new Both(log, lists)));
        var end = user.request(Method.GET, story.uri());
        assertThat(end.code()).as("code").isEqualTo(story.code());
        assertThat(end.uri().path()).as("path").isEqualTo(story.path());
        var json = JsonMapper.shared();
        var body = json.valueToTree(end.content());
        story.body().forEach((key, value) ->
                assertThat(body.at("/" + key.replace('.', '/')).toString()).as(key).isEqualTo(json.valueToTree(value).toString()));
        assertThat(unindented(Stree.render(log.flush()))).as("golden").isEqualTo(unindented(golden(story)));
    }

    /** The stree of the goldens draws the branches before the second line of a value too; the one of tools/stree does not. */
    private static String unindented(String tree) {
        return tree.lines().map(line -> line.contains("── ") ? line : line.replaceFirst("^[│ ]+", "")).collect(Collectors.joining("\n"));
    }

    private static String golden(Story story) {
        try {
            return new ClassPathResource("kata/golden/" + story.slug() + ".stree.txt").getContentAsString(StandardCharsets.UTF_8).stripTrailing();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private record Both(ResourceObserver first, ResourceObserver second) implements ResourceObserver {
        @Override
        public Scope linkRequest(Method method, AppUri uri, List<LinkStep> links) {
            return first.linkRequest(method, uri, links);
        }

        @Override
        public Scope resourceRequest(Method method, AppUri uri) {
            var outer = first.resourceRequest(method, uri);
            var inner = second.resourceRequest(method, uri);

            return new Scope() {
                @Override
                public void close(int code) {
                    inner.close(code);
                    outer.close(code);
                }

                @Override
                public void fail(RuntimeException exception) {
                    inner.fail(exception);
                    outer.fail(exception);
                }
            };
        }
    }
}
