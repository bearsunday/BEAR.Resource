package todo;

import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import bear.resource.story.Story;
import bear.resource.story.StoryRunner;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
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
}
