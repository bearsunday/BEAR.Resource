package street;

import bear.resource.story.Story;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.ActiveProfiles;

/**
 * The cache changes neither what a story ends in nor its way there: a kept state is still a request in the log. What only reads is
 * followed twice, the second time with everything kept.
 */
@ActiveProfiles("fake")
class GoldenWithCacheTest extends AbstractGoldenTest {
    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        followResources(story);
        if (!story.uri().contains(":do")) {
            followResources(story);
        }
    }
}
