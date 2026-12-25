package sales;

import bear.resource.story.Story;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.TestPropertySource;
@TestPropertySource(properties = {"sales.sample-data=true", "spring.datasource.url=jdbc:sqlite:target/golden.sqlite3"})
class GoldenOnSqlTest extends AbstractGoldenTest {
    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        followResources(story);
    }
}
