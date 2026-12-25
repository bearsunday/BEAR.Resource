package street;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.Story;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles("fake")
@TestPropertySource(properties = "bear.resource.http.app=/api")
class GoldenOnApiTest extends AbstractGoldenTest {
    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        browser("application/hal+json").run(story);
    }

    /** The API takes a form too, which any site can make a browser send. */
    @Test
    void aFormOfAnotherSiteIsRefused() {
        var form = Map.of("title", "x", "body", "x", "shopIds", "1", "publishDate", "2026-12-15");

        assertThat(withoutToken().send("POST", "/office-notices", form).code()).isEqualTo(403);
        assertThat(browser("application/hal+json").send("POST", "/office-notices", form).code()).isEqualTo(201);
    }
}
