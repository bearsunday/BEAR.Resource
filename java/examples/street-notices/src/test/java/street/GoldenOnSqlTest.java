package street;

import bear.resource.story.Story;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.annotation.Import;

@Import(CacheOff.class)
class GoldenOnSqlTest extends AbstractGoldenTest {
    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        followResources(story);
    }
}
