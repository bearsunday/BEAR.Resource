package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import clinic.domain.SampleData;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

/** The stories over the API, by the links of HAL. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "bear.resource.http=app")
@Import(World.class)
@ActiveProfiles("fake")
class ApiHttpTest {
    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    static List<Story> stories() {
        return Story.load("/stories.json");
    }

    @BeforeEach
    void startAgain() {
        data.reset();
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var user = new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "application/hal+json"));

        var end = user.follow(story.uri());

        assertThat(end.code()).isEqualTo(story.code());
        assertThat(end.path()).isEqualTo(story.path());
        AbstractStoryTest.assertBody(JsonMapper.shared().readTree(end.view()), story);
    }
}
