package bear.resource.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(properties = "bear.resource.http.page=/", webEnvironment = WebEnvironment.RANDOM_PORT)
class ErrorPageTest {
    @LocalServerPort
    private int port;

    @Test
    void theErrorPageSaysWhatIsWrongWithEachField() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/event")).header("Accept", "text/html").build();
        var page = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(page.statusCode()).isEqualTo(400);
        assertThat(page.body()).contains("<h1>400</h1>", "<p>title required: Give the event a title</p>");
    }
}
