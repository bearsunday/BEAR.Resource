package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

/** The stories that only read, by the links of HAL. A write needs a CSRF token, which HAL has no place for. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {"bear.resource.http.app=/", "bear.resource.http.page="})
@Import(World.class)
@ActiveProfiles({"fake", "dev-login"})
class ApiHttpTest {
    @LocalServerPort
    private int port;

    static List<Story> stories() {
        return Story.load("/stories.json").stream().filter(story -> !story.uri().contains("self:do")).toList();
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var user = new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "application/hal+json"));
        if (story.actor() != null) {
            AbstractPageTest.signIn(user, story.actor());
        }

        var end = user.follow(story.uri());

        assertThat(end.code()).isEqualTo(story.code());
        assertThat(end.path()).isEqualTo(story.path());
        AbstractStoryTest.assertBody(JsonMapper.shared().readTree(end.view()), story);
    }
}
