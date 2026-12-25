package bear.resource.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = "bear.resource.http.page=/")
@AutoConfigureMockMvc
class PageEndpointTest {
    @Autowired
    private MockMvcTester http;

    @Test
    void aPageIsTheViewOfItsPath() {
        assertThat(http.get().uri("/event?title=a")).hasStatusOk().bodyText().contains("<h1>a</h1>");
    }

    @Test
    void aRefusalOnAnyPageIsTheProblemViewWithItsCode() {
        assertThat(http.get().uri("/event?title=missing")).hasStatus(404).bodyText().contains("<p>none</p>");
        assertThat(http.post().uri("/event").param("title", "")).hasStatus(409).bodyText().contains("<p>&lt;empty&gt;</p>");
    }

    @Test
    void aWriteLeadsToAPage() {
        assertThat(http.post().uri("/event").param("title", "a")).hasStatus(303).hasHeader("Location", "/event?title=a");
    }

    @Test
    void aBadRequestIsLeftToTheErrorPageOfSpring() {
        assertThat(http.get().uri("/event")).hasStatus(400).failure()
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getReason()).contains("title is required"));
    }
}
