package event;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import event.domain.SampleData;
import event.security.ApplyLimit;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** The pages as a browser gets them: with cookies and the tokens of the forms. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(World.class)
@ExtendWith(OutputCaptureExtension.class)
abstract class AbstractPageTest {
    static final String OPEN = AbstractStoryTest.OPEN;
    static final String APPLY = "app://self/events#link=self:goEvent?eventId=" + OPEN
            + ",self:doApplyEvent?attendeeName=%3Cb%3E%E5%B1%B1%E5%8F%A3%3C%2Fb%3E&email=Hana%40example.net";

    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    @Autowired
    private World.MovableClock clock;

    @Autowired
    private ApplyLimit limit;

    static List<Story> stories() {
        return Story.load("/kata/stories.json").stream().filter(story -> !story.apiOnly()).toList();
    }

    @BeforeEach
    void startAgain() {
        clock.at(World.START);
        data.reset();
        limit.reset();
    }

    HttpStoryRunner browser() {
        return new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "text/html"));
    }

    HttpStoryRunner signedIn(String name) {
        var browser = browser();
        var button = Jsoup.parse(browser.send("GET", "/login", Map.of()).view()).select("main button").stream()
                .filter(element -> element.text().equals(name)).findFirst().orElseThrow();
        var form = button.closest("form");
        var answer = browser.send("POST", "/login", Map.of(
                "email", form.select("[name=email]").attr("value"), "_csrf", form.select("[name=_csrf]").attr("value")));
        assertThat(answer.location()).endsWith("/organizer-events");

        return browser;
    }

    static Document html(HttpStoryRunner.Page page) {
        return Jsoup.parse(page.view());
    }

    static void refused(HttpStoryRunner.Page page, int code, String sentence, String back) {
        assertThat(page.code()).isEqualTo(code);
        assertThat(html(page).select("[role=alert]").text()).contains(sentence);
        assertThat(html(page).select("p > a").attr("href")).isEqualTo(back);
        assertThat(page.view()).doesNotContain("Exception");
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
            var form = Jsoup.parse(login.body()).select("main form:has([name=email])").first();
            var body = form.select("[name=email], [name=_csrf]").stream()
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
        var user = story.actor() == null ? browser() : signedIn(story.actor() == 1 ? "田中美咲" : "小林誠");
        var end = user.run(story);

        if (end.code() >= 400) {
            assertThat(html(end).select("[role=alert]").text()).contains(String.valueOf(story.body().get("message")));
        }
    }

    @Test
    void theEntranceIsTheListOfEvents() {
        var entrance = browser().send("GET", "/", Map.of());
        assertThat(entrance.code()).isEqualTo(303);
        assertThat(entrance.location()).endsWith("/events");
        var page = html(browser().send("GET", "/events", Map.of()));

        assertThat(page.select("li .title").eachText()).containsExactly("はじめての陶芸教室", "Java もくもく会", "少人数の読書会", "春の料理教室");
        assertThat(page.select("li .availability").eachText()).containsExactly("満席", "受付中", "受付中", "締切");
        assertThat(page.select("li time").get(1).text()).isEqualTo("2026-01-22 (木) 14:00");
        assertThat(page.select("li time").get(1).attr("datetime")).isEqualTo("2026-01-22T05:00:00Z");
    }

    @Test
    void theDescriptionIsMarkdownAndATagInItIsText() {
        var organizer = signedIn("田中美咲");
        assertThat(html(browser().send("GET", "/event", Map.of("eventId", OPEN))).select(".description h2, .description li, .description a"))
                .hasSize(4);
        organizer.follow("app://self/organizer-events#link=self:goOrganizerEvent?eventId=" + OPEN
                + ",self:doUpdateEvent?description=%3Cscript%3Ealert%281%29%3C%2Fscript%3E%5Bx%5D%28javascript%3Aalert%281%29%29");
        var page = html(browser().send("GET", "/event", Map.of("eventId", OPEN)));

        assertThat(page.select(".description").text()).contains("<script>alert(1)</script>");
        assertThat(page.select(".description script")).isEmpty();
        assertThat(page.select(".description a").attr("href")).isEmpty();
    }

    @Test
    void theCopyShowsWhatWasSentAndTheLinkAloneOpensIt() {
        var copy = browser().follow(APPLY);
        assertThat(copy.path()).isEqualTo("/application");
        var page = html(copy);
        assertThat(page.select(".attendeeName").text()).isEqualTo("<b>山口</b>");
        assertThat(page.select(".email").text()).isEqualTo("hana@example.net");
        assertThat(page.select(".appliedAt").text()).isEqualTo("2026-01-15 (木) 18:00");

        var token = page.select("[name=token]").attr("value");
        assertThat(html(browser().send("GET", "/application", Map.of("token", token))).select(".email").text()).isEqualTo("hana@example.net");
    }

    @Test
    void thePersonIsInNoOpenPageNorInTheLog(CapturedOutput output) {
        var copy = html(browser().follow(APPLY));
        var token = copy.select("[name=token]").attr("value");
        browser().follow(APPLY);
        browser().follow(APPLY.replace("Hana%40example.net", "hana.example.net"));
        browser().send("GET", "/application", Map.of("token", token + "x"));
        browser().send("GET", "/application-cancel", Map.of("token", token));
        browser().send("POST", "/application-cancel", Map.of("token", token));
        browser().follow("app://self/application?token=" + token + "#link=self:doCancelApplication");

        assertThat(browser().send("GET", "/event", Map.of("eventId", OPEN)).view()).doesNotContain("@example.net").doesNotContain("伊藤");
        for (var path : List.of("/applicants", "/applicants-csv", "/organizer-event")) {
            var page = browser().send("GET", path, Map.of("eventId", OPEN));
            assertThat(page.code()).isEqualTo(302);
            assertThat(page.location()).endsWith("/login");
        }

        assertThat(output.getAll()).doesNotContain(token).doesNotContainIgnoringCase("hana@example").doesNotContain("hana.example").doesNotContain("山口");
    }

    @Test
    void thePagesOfAPersonAreNotKeptAndTellNobodyTheirAddress() throws Exception {
        var token = html(browser().follow(APPLY)).select("[name=token]").attr("value");
        try (var http = HttpClient.newHttpClient()) {
            var response = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/application?token=" + token)).build(),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
            assertThat(response.headers().firstValue("Referrer-Policy")).hasValue("no-referrer");
            assertThat(Jsoup.parse(response.body()).select("a[href^=http], script, img")).isEmpty();
        }
    }

    @ParameterizedTest
    @CsvSource({
        "1, 'doCancelEvent doCloseEvent doUpdateEvent'", "4, 'doCancelEvent doUpdateEvent'",
        "5, 'doDeleteEvent doPublishEvent doUpdateEvent'", "6, ''", "7, ''", "8, doDeleteEvent"})
    void anEventOffersWhatItsStateAllows(int number, String offered) {
        var id = "1f0c000%d-5b7e-4c3a-9d21-6a8e4f2b000%d".formatted(number, number);
        var page = html(signedIn("田中美咲").send("GET", "/organizer-event", Map.of("eventId", id)));

        assertThat(String.join(" ", page.select("main form").eachAttr("class").stream().sorted().toList())).isEqualTo(offered);
        assertThat(page.select("[name=startsAt]").size()).isEqualTo(number == 5 ? 1 : 0);
    }

    /** What a browser sends: the time in Japan, without a zone. */
    @Test
    void aTimeIsWrittenAndShownInJapan() {
        var made = signedIn("田中美咲").follow("app://self/organizer-events#link=self:doCreateEvent?title=t&place=p&capacity=5&description=d"
                + "&startsAt=2026-02-10T09%3A00&endsAt=2026-02-10T23%3A45");

        assertThat(html(made).select(".startsAt").first().text()).isEqualTo("2026-02-10 (火) 09:00");
        assertThat(html(made).select("time.startsAt").attr("datetime")).isEqualTo("2026-02-10T00:00:00Z");
        assertThat(html(made).select("[name=endsAt]").attr("value")).isEqualTo("2026-02-10T23:45");
    }

    @ParameterizedTest
    @CsvSource({
        "'title=&startsAt=2026-02-10T09:00&endsAt=2026-02-10T10:00&place=p&capacity=5&description=d', 題名を入れてください",
        "'title=t&startsAt=&endsAt=2026-02-10T10:00&place=p&capacity=5&description=d', 始まる日時を入れてください",
        "'title=t&startsAt=2026-02-10T09:00&endsAt=2026-02-10T10:00&place=p&capacity=abc&description=d', 定員を",
        "'title=t&startsAt=2026-02-10T09:00&endsAt=2026-02-10T08:00&place=p&capacity=5&description=d', 終わる日時は始まる日時より後にしてください",
    })
    void badInputOfAnOrganizerIsTold(String fields, String sentence) {
        refused(signedIn("田中美咲").follow("app://self/organizer-events#link=self:doCreateEvent?" + fields.replace(":", "%3A")), 400, sentence, "/organizer-events");
    }

    @Test
    void refusalsAreShownWithTheWayBack() {
        refused(browser().follow("app://self/event?eventId=" + OPEN + "#link=self:doApplyEvent?attendeeName=&email=a%40example.net"),
                400, "名前を入れてください", "/events");
        refused(browser().follow("app://self/event?eventId=" + OPEN + "#link=self:doApplyEvent?attendeeName=a&email=a"),
                400, "メールアドレスを正しい形で入れてください", "/events");
        refused(browser().send("GET", "/event", Map.of()), 400, "正しくありません", "/events");
        refused(signedIn("小林誠").send("GET", "/nothing", Map.of()), 404, "そのページは見つかりません", "/organizer-events");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/applications", "/application-cancel", "/event-publish", "/logout"})
    void aFormWithoutItsTokenIsRefused(String path) {
        refused(signedIn("田中美咲").send("POST", path, Map.of("eventId", OPEN)), 403, "送信を確かめられませんでした", "/organizer-events");
    }

    @Test
    void anAttendeeNeedsTheTokenOfTheFormToo() {
        refused(browser().send("POST", "/applications", Map.of("eventId", OPEN, "attendeeName", "a", "email", "a@example.net")),
                403, "送信を確かめられませんでした", "/events");
    }
}
