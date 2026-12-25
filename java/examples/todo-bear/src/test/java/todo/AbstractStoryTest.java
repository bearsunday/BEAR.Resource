package todo;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.story.Story;
import bear.resource.story.StoryRunner;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import todo.domain.SampleData;

/** Every story of the PHP application against its goldens. */
@SpringBootTest
@Import(FixedClock.class)
abstract class AbstractStoryTest {
    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private SampleData data;

    @Autowired
    private FixedClock.SequentialIds ids;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    @BeforeEach
    void startAgain() {
        data.reset();
        ids.reset();
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        new StoryRunner(registry, options).run(story, "/kata/golden");
    }

    /** The story of the clear ends in the done todos alone, so the open ones are compared here. */
    @Test
    void clearingTheDoneTodosLeavesTheOpenOnes() {
        var user = new ResourceClient(registry, options.declared(ResourceObserver.NONE));
        var open = user.request(Method.GET, "app://self/todos", Map.of("listId", 1, "done", false)).content();

        user.request(Method.DELETE, "app://self/todo-clear", Map.of("listId", 1));

        assertThat(user.request(Method.GET, "app://self/todos", Map.of("listId", 1)).content()).isEqualTo(open);
    }
}
