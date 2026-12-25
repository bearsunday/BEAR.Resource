package sales;

import bear.resource.story.Story;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
@ActiveProfiles("fake")
@TestPropertySource(properties = "bear.resource.http.app=/api")
class GoldenOnApiTest extends AbstractGoldenTest {
    @ParameterizedTest
    @MethodSource("storiesOfPages")
    void story(Story story) {
        followHttp(story, "application/hal+json");
    }
}
