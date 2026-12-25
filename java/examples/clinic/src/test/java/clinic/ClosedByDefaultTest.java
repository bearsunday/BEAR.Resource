package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/** Without the profile dev-login there is no way in. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("fake")
class ClosedByDefaultTest {
    @LocalServerPort
    private int port;

    @Test
    void nobodySignsInWithTheDevelopmentLogin() {
        var browser = new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "text/html"));

        assertThat(browser.send("GET", "/day", Map.of()).code()).isEqualTo(401);
        assertThat(browser.send("GET", "/login", Map.of()).code()).isEqualTo(401);
        assertThat(browser.send("POST", "/login", Map.of("userId", "1")).code()).isIn(401, 403);
        assertThat(browser.send("GET", "/slots", Map.of()).code()).isEqualTo(200);
    }
}
