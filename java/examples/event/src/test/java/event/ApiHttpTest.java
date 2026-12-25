package event;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** The API as HAL, with no sign-in connected. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "bear.resource.http.app=/api")
@Import(World.class)
@ActiveProfiles("fake")
class ApiHttpTest {
    @LocalServerPort
    private int port;

    private HttpStoryRunner user() {
        return new HttpStoryRunner(URI.create("http://localhost:" + port + "/api"), Map.of("Accept", "application/hal+json"));
    }

    @Test
    void anAttendeeReadsTheEventsByTheirLinks() {
        var event = user().follow("app://self/events#link=self:goEvent?eventId=" + AbstractStoryTest.OPEN);

        assertThat(event.code()).isEqualTo(200);
        assertThat(event.view()).contains("\"doApplyEvent\"").contains("\"remainingSeats\":17").doesNotContain("@example.net");
    }

    @Test
    void theApplicantsAreRefusedWithoutASignIn() {
        for (var path : new String[] {"/applicants", "/applicants-csv", "/organizer-event"}) {
            var page = user().send("GET", path, Map.of("eventId", AbstractStoryTest.OPEN));

            assertThat(page.code()).isEqualTo(401);
            assertThat(page.view()).contains("ログインしてください").doesNotContain("@example.net");
        }
    }
}
