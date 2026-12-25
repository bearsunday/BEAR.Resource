package approval;

import static approval.AbstractStoryTest.DRAFT;
import static approval.AbstractStoryTest.request;
import static org.assertj.core.api.Assertions.assertThat;

import approval.domain.SampleData;
import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** The API as HAL. It keeps the CSRF protection, so a client sends the token of its session in a header. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "bear.resource.http.app=/api")
@ActiveProfiles({"fake", "dev-login"})
@Import(AbstractGoldenTest.Fixed.class)
class ApiHttpTest {
    private static final Map<Integer, String> EMAILS = Map.of(
            1, "hanako@example.com", 2, "taro@example.com", 3, "ichiro@example.com", 4, "ken@example.com", 5, "mayu@example.com");

    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    @Autowired
    private StoryWorld.SequentialIds ids;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    @BeforeEach
    void startAgain() {
        data.reset();
        ids.reset();
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) throws Exception {
        signedIn(EMAILS.get(story.actor())).run(story);
    }

    @Test
    void withoutASignInItAnswers401() {
        var page = new HttpStoryRunner(uri("/api"), Map.of()).send("GET", "/requests", Map.of());

        assertThat(page.code()).isEqualTo(401);
        assertThat(page.view()).contains("ログインしてください");
    }

    @Test
    void aStoryFollowsTheLinksOfTheApi() throws Exception {
        var runner = signedIn("hanako@example.com");
        var submitted = runner.follow("app://self" + request(DRAFT, "self:doUpdateRequest?title=x", "self:doSubmitRequest"));

        assertThat(submitted.code()).isEqualTo(200);
        assertThat(submitted.contentType()).isEqualTo("application/hal+json");
        assertThat(submitted.view()).contains("\"title\":\"x\"", "\"status\":\"submitted\"", "\"_links\"");
        assertThat(runner.send("GET", "/inbox", Map.of()).code()).isEqualTo(403);
        assertThat(runner.send("PUT", "/request-edit", Map.of("requestId", DRAFT, "title", "")).code()).isEqualTo(400);
        assertThat(runner.send("GET", "/request", Map.of("requestId", "none")).view()).contains("その稟議は見つかりません");
    }

    @Test
    void theLinksAreThoseOfTheReader() throws Exception {
        assertThat(signedIn("hanako@example.com").send("GET", "/requests", Map.of()).view()).doesNotContain("goApprovalInbox");
        var taro = signedIn("taro@example.com");
        assertThat(taro.send("GET", "/requests", Map.of()).view()).contains("goApprovalInbox");
        assertThat(taro.send("GET", "/request", Map.of("requestId", AbstractStoryTest.SUBMITTED)).view())
                .contains("goHistory").doesNotContain("doUpdateRequest", "doWithdrawRequest");
        assertThat(taro.send("GET", "/request-history", Map.of("requestId", AbstractStoryTest.SUBMITTED)).view())
                .contains("goReview").doesNotContain("goRequest");
    }

    private HttpStoryRunner signedIn(String email) throws IOException, InterruptedException {
        var cookies = new CookieManager();
        var http = HttpClient.newBuilder().cookieHandler(cookies).build();
        var body = "email=" + email + "&_csrf=" + java.net.URLEncoder.encode(token(http), java.nio.charset.StandardCharsets.UTF_8);
        http.send(HttpRequest.newBuilder(uri("/login")).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), BodyHandlers.discarding());

        return new HttpStoryRunner(uri("/api"), Map.of(
                "X-CSRF-TOKEN", token(http),
                "Cookie", cookies.getCookieStore().getCookies().getFirst().toString().replace("\"", "")));
    }

    private String token(HttpClient http) throws IOException, InterruptedException {
        var page = http.send(HttpRequest.newBuilder(uri("/login")).build(), BodyHandlers.ofString()).body();

        return Jsoup.parse(page).select("[name=_csrf]").first().attr("value");
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
