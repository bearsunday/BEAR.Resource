package street;

import bear.resource.story.Story;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("fake")
class GoldenOnPageTest extends AbstractGoldenTest {
    @ParameterizedTest
    @MethodSource("storiesOfPages")
    void story(Story story) {
        browser("text/html").run(story);
    }
}
