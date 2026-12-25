package lending;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lending.domain.SampleData;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** The pages as a browser gets them: with cookies and the tokens of the forms. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(World.class)
abstract class AbstractPageTest {
    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    @Autowired
    private World.MovableClock clock;

    static List<Story> stories() {
        return Story.load("/kata/stories.json").stream().filter(story -> !story.apiOnly()).toList();
    }

    @BeforeEach
    void startAgain() {
        clock.at(World.START);
        data.reset();
    }

    HttpStoryRunner signedIn(Integer id) {
        var browser = new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "text/html"));
        var form = html(browser.send("GET", "/login", Map.of()));
        var answer = browser.send("POST", "/login", Map.of("id", id.toString(), "_csrf", form.select("[name=_csrf]").attr("value")));
        assertThat(answer.location()).endsWith("/equipments");

        return browser;
    }

    static Document html(HttpStoryRunner.Page page) {
        return Jsoup.parse(page.view());
    }

    /** The browser asks for the icon by itself, without the session the sign-in has just begun. */
    @Test
    void theIconOfABrowserDoesNotEndTheSessionOfTheSignIn() throws Exception {
        var origin = "http://localhost:" + port;
        try (var http = HttpClient.newHttpClient(); var icons = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()) {
            var login = http.send(HttpRequest.newBuilder(URI.create(origin + "/login")).build(), HttpResponse.BodyHandlers.ofString());
            var icon = icons.send(HttpRequest.newBuilder(URI.create(origin + "/favicon.ico")).build(), HttpResponse.BodyHandlers.discarding());
            var session = Stream.of(login, icon).flatMap(answer -> answer.headers().allValues("Set-Cookie").stream())
                    .filter(cookie -> cookie.startsWith("JSESSIONID=")).map(cookie -> cookie.split(";")[0]).reduce((first, last) -> last).orElseThrow();
            var form = Jsoup.parse(login.body()).select("main form:has([name=id])").first();
            var body = form.select("[name=id], [name=_csrf]").stream()
                    .map(field -> field.attr("name") + '=' + URLEncoder.encode(field.attr("value"), StandardCharsets.UTF_8)).collect(Collectors.joining("&"));
            var answer = http.send(HttpRequest.newBuilder(URI.create(origin + "/login")).header("Cookie", session)
                    .header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                    HttpResponse.BodyHandlers.discarding());

            assertThat(answer.statusCode()).isEqualTo(302);
            assertThat(icon.statusCode()).isEqualTo(404);
        }
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var end = signedIn(story.actor()).run(story);

        if (end.code() >= 400) {
            assertThat(html(end).select("[role=alert]").text()).isEqualTo(story.body().get("message"));
        }
    }

    @Test
    void theNextPageAndTheEquipmentKeepWhatWasSearched() {
        var browser = signedIn(1);
        var page = html(browser.send("GET", "/equipments", Map.of(
                "keyword", "", "category", "", "startOn", "2026-01-26", "endOn", "2026-01-27", "free", "true")));

        assertThat(page.select(".pager a[title=次のページ]").attr("href"))
                .isEqualTo("/equipments?startOn=2026-01-26&endOn=2026-01-27&free=true&page=2");
        assertThat(page.select(".search [name=startOn]").attr("value")).isEqualTo("2026-01-26");
        assertThat(page.select(".search [name=free]").hasAttr("checked")).isTrue();
        assertThat(page.select(".count").text()).isEqualTo("9");
        assertThat(page.select("a.goEquipment").first().attr("href")).endsWith("&startOn=2026-01-26&endOn=2026-01-27");
        var equipment = html(browser.send("GET", "/equipment", Map.of("equipmentId", "table-1", "startOn", "2026-01-26", "endOn", "2026-01-27")));
        assertThat(equipment.select("dd").first().text()).isEqualTo("行事");
        assertThat(equipment.select(".doReserve [name=endOn]").attr("value")).isEqualTo("2026-01-27");
    }

    @Test
    void aFormWithoutADaySaysWhichOne() {
        var refused = signedIn(1).follow("app://self/equipment?equipmentId=table-1#link=self:doReserve?startOn=2026-01-20&endOn=");

        assertThat(refused.code()).isEqualTo(400);
        assertThat(html(refused).select("[role=alert]").text()).isEqualTo("返す日を入れてください");
    }

    @Test
    void theDayTakesTheButtonsAway() {
        var browser = signedIn(1);
        assertThat(html(browser.send("GET", "/loan", Map.of("loanId", "sato-projector"))).select(".doExtendLoan")).hasSize(1);
        clock.at(Instant.parse("2026-01-17T03:00:00Z"));
        var late = html(browser.send("GET", "/loan", Map.of("loanId", "sato-projector")));

        assertThat(late.select(".doExtendLoan")).isEmpty();
        assertThat(late.select(".late").text()).isEqualTo("1 日遅れ");
    }

    @Test
    void theWorkOfTheDeskIsShownToTheStaffOnly() {
        var equipment = Map.of("equipmentId", "projector-1");

        assertThat(html(signedIn(1).send("GET", "/equipment", equipment)).select(".staff, .goDesk")).isEmpty();
        assertThat(html(signedIn(3).send("GET", "/equipment", equipment)).select(".staff, .goDesk")).hasSize(2);
    }
}
