package todo;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import todo.domain.SampleData;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FixedClock.class)
abstract class AbstractHttpStoryTest {
    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    @Autowired
    private FixedClock.SequentialIds ids;

    @BeforeEach
    void startAgain() {
        data.reset();
        ids.reset();
    }

    /** The media type the client asks for. */
    abstract String accept();

    /** A browser on a page of the application, or a script on it. Either sends the CSRF token of its session. */
    HttpStoryRunner user() {
        var cookies = new CookieManager();
        try (var http = HttpClient.newBuilder().cookieHandler(cookies).build()) {
            var page = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/lists")).build(), BodyHandlers.ofString());
            var session = cookies.getCookieStore().getCookies().getFirst();

            return new HttpStoryRunner(base(), Map.of(
                    "Accept", accept(),
                    "Cookie", session.getName() + '=' + session.getValue(),
                    "X-CSRF-TOKEN", Jsoup.parse(page.body()).select("[name=_csrf]").attr("value")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Has no token but that of the forms it is shown. */
    HttpStoryRunner stranger() {
        return new HttpStoryRunner(base(), Map.of("Accept", accept()));
    }

    private URI base() {
        return URI.create("http://localhost:" + port + (accept().contains("hal") ? "/api" : ""));
    }

    /** On a page the token has to be in the form that is followed. */
    void follow(Story story) {
        (accept().contains("hal") ? user() : stranger()).run(story);
    }

    @Test
    void aFormOfAnotherSiteIsRefused() {
        assertThat(stranger().send("POST", "/lists", Map.of("listName", "x")).code()).isEqualTo(403);
        assertThat(user().send("GET", "/lists", Map.of()).view()).doesNotContain(">x<", "\"x\"");
    }
}
