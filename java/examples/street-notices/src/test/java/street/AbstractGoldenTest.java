package street;

import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import bear.resource.story.Story;
import bear.resource.story.StoryRunner;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;

/** The stories of the PHP application, with its goldens as they are. */
abstract class AbstractGoldenTest extends AbstractStreetTest {
    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    static List<Story> storiesOfPages() {
        return stories().stream().filter(story -> !story.apiOnly()).toList();
    }

    void followResources(Story story) {
        new StoryRunner(registry, options).run(story, "/kata/golden");
    }
}
