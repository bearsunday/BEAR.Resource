package street;

import bear.resource.story.Story;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class GoldenOnSqlTest extends AbstractGoldenTest {
    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        followResources(story);
    }
}
