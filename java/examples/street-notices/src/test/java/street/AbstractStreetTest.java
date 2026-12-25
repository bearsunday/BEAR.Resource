package street;

import bear.resource.cache.ResourceCache;
import bear.resource.story.HttpStoryRunner;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Objects;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import street.domain.IdGenerator;
import street.domain.SampleData;

/** Every test starts from the sample data, with the time and the ids of the PHP tests. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(AbstractStreetTest.Fixed.class)
abstract class AbstractStreetTest {
    static final String YEAR_END = "d6661879-41d2-44d6-914a-55cab857ed74";

    @TestConfiguration
    static class Fixed {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-15T01:00:00Z"), ZoneOffset.UTC);
        }

        @Bean
        @Primary
        SequentialIds sequentialIds() {
            return new SequentialIds();
        }
    }

    static final class SequentialIds implements IdGenerator {
        private int count;

        @Override
        public String next() {
            return "00000000-0000-4000-8000-%012d".formatted(++count);
        }
    }

    @Autowired
    private SampleData data;

    @Autowired
    private SequentialIds ids;

    @Autowired
    private CacheManager caches;

    @LocalServerPort
    private int port;

    @BeforeEach
    void startAgain() {
        data.reset();
        // The sample data is not written by a resource, so nothing purges what the test before has read
        Objects.requireNonNull(caches.getCache(ResourceCache.CACHE)).clear();
        ids.count = 0;
    }

    HttpStoryRunner browser(String accept) {
        return accept.contains("hal") ? api() : new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", accept));
    }

    /** A script on a page of the application, which sends the CSRF token of its session in a header. */
    private HttpStoryRunner api() {
        var cookies = new CookieManager();
        try (var http = HttpClient.newBuilder().cookieHandler(cookies).build()) {
            var page = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/office-notices")).build(), BodyHandlers.ofString());
            var session = cookies.getCookieStore().getCookies().getFirst();

            return new HttpStoryRunner(URI.create("http://localhost:" + port + "/api"), Map.of(
                    "Accept", "application/hal+json",
                    "Cookie", session.getName() + '=' + session.getValue(),
                    "X-CSRF-TOKEN", Jsoup.parse(page.body()).select("[name=_csrf]").attr("value")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    HttpStoryRunner withoutToken() {
        return new HttpStoryRunner(URI.create("http://localhost:" + port + "/api"), Map.of("Accept", "application/hal+json"));
    }
}
