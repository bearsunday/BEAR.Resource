package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import clinic.domain.SampleData;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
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

/** The pages as a browser gets them. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(World.class)
abstract class AbstractPageTest {
    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    static List<Story> stories() {
        return Story.load("/stories.json").stream().filter(story -> !story.apiOnly()).toList();
    }

    @BeforeEach
    void startAgain() {
        data.reset();
    }

    HttpStoryRunner browser() {
        return new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "text/html"));
    }

    HttpStoryRunner signedIn(int userId) {
        var browser = browser();
        signIn(browser, userId);

        return browser;
    }

    /** Where the sign-in leads. */
    static String signIn(HttpStoryRunner browser, int userId) {
        var token = html(browser.send("GET", "/login", Map.of())).select("main [name=_csrf]").attr("value");
        var answer = browser.send("POST", "/login", Map.of("userId", String.valueOf(userId), "_csrf", token));
        assertThat(answer.code()).isEqualTo(302);

        return URI.create(String.valueOf(answer.location())).getPath();
    }

    static Document html(HttpStoryRunner.Page page) {
        return Jsoup.parse(page.view());
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var end = (story.actor() == null ? browser() : signedIn(story.actor())).run(story);

        if (story.body().containsKey("message")) {
            assertThat(html(end).select("[role=alert]").text()).isEqualTo(story.body().get("message"));
        }
    }

    @Test
    void theSlotsOfADay() {
        var page = html(browser().send("GET", "/slots", Map.of("doctorId", "1", "date", "2026-01-16")));

        assertThat(page.select(".doctors a").eachText()).containsExactly("桜井先生", "佐々木先生");
        assertThat(page.select(".doctors [aria-current]").text()).isEqualTo("桜井先生");
        assertThat(page.select("time.date").text()).isEqualTo("2026-01-16 (金)");
        assertThat(page.select(".slot").eachText()).hasSize(12).startsWith("09:00", "09:30");
        assertThat(page.select(".slot.taken").eachText()).containsExactly("09:30");
        assertThat(page.select(".days a.goSlotList").eachAttr("href")).containsExactly("/slots?doctorId=1&date=2026-01-15", "/slots?doctorId=1&date=2026-01-19");
        assertThat(page.select("input[name=time][disabled]").eachAttr("value")).containsExactly("09:30");
    }

    @Test
    void theCopyShowsWhatWasWritten() {
        var page = html(signedIn(ActingUser.NAKAMURA).follow("app://self/slots?date=2026-01-16#link=self:goQuestionnaire?time=09%3A00,self:doBook?symptoms=%E7%86%B1%0D%0A%3Ci%3E&medicine=%E3%80%80"));

        assertThat(page.select("dd").eachText()).containsExactly("2026-01-16 (金) 09:00", "桜井先生", "中村優", "090-2222-3333", "熱 <i>", "予約");
    }

    /** The links of a page are written by hand, so nothing but this notices one that forgets the doctor. */
    @Test
    void everyPageLeadsBackToTheSameDoctor() {
        var chosen = Map.of("doctorId", "2", "date", "2026-01-16", "time", "09:30");
        assertThat(html(browser().send("GET", "/slots", chosen)).select(".days a.goSlotList").eachAttr("href")).allMatch(href -> href.contains("doctorId=2"));
        assertThat(html(signedIn(ActingUser.NAKAMURA).send("GET", "/questionnaire", chosen)).select("main a.goSlotList").attr("href")).contains("doctorId=2");
        assertThat(html(signedIn(ActingUser.RECEPTION).send("GET", "/booking", Map.of("bookingId", AbstractStoryTest.WATANABES))).select("main a.goSlotList").attr("href"))
                .contains("doctorId=2");
    }

    @Test
    void theQuestionnaireIsReadWithTheBooking() {
        assertThat(html(signedIn(ActingUser.RECEPTION).send("GET", "/booking", Map.of("bookingId", AbstractStoryTest.SATOS))).select(".symptoms, .medicine").eachText())
                .containsExactly("昨日から喉が痛い", "花粉症の薬");
        assertThat(html(signedIn(ActingUser.RECEPTION).send("GET", "/booking", Map.of("bookingId", AbstractStoryTest.TAKAHASHIS))).select(".symptoms, .medicine").eachText())
                .containsExactly("問診票はありません");
    }

    @Test
    void aBookingOffersWhatItsStateAllows() {
        var today = html(signedIn(ActingUser.RECEPTION).send("GET", "/day", Map.of()));
        assertThat(today.select("tbody tr").eachText()).containsExactly(
                "09:00 桜井先生 山田花子 090-1111-0001 終了", "10:30 桜井先生 鈴木一郎 090-1111-0002 来院 診察を終える", "14:00 桜井先生 佐藤健 090-1111-0003 予約 来院した",
                "14:00 佐々木先生 渡辺結衣 090-1111-0007 予約 来院した");
        assertThat(html(signedIn(ActingUser.RECEPTION).send("GET", "/day", Map.of("date", "2026-01-16"))).select("tbody form")).isEmpty();
        assertThat(html(signedIn(ActingUser.RECEPTION).send("GET", "/booking", Map.of("bookingId", "b0c00002-3c1f-4d52-8a90-5b7e1f2a0002"))).select("main form")).isEmpty();
        assertThat(html(browser().send("GET", "/slots", Map.of("date", "2026-02-16"))).select("main form")).isEmpty();
    }

    @Test
    void whatIsMissingIsTold() {
        var page = signedIn(ActingUser.NAKAMURA).follow("app://self/slots?date=2026-01-16#link=self:goQuestionnaire?time=09%3A00,self:doBook?symptoms=%E3%80%80");

        assertThat(page.code()).isEqualTo(400);
        assertThat(html(page).select("[role=alert] li").eachText()).containsExactly("今の症状を入れてください（500 文字まで）");
        assertThat(html(signedIn(ActingUser.NAKAMURA).follow("app://self/slots?date=2026-01-16#link=self:goQuestionnaire")).select("[role=alert]").text())
                .isEqualTo("時間を選んでください");
    }

    @Test
    void aFormWithoutItsTokenIsRefused() {
        assertThat(signedIn(ActingUser.TAKAHASHI).send("POST", "/booking-cancel", Map.of("bookingId", AbstractStoryTest.TAKAHASHIS)).code()).isEqualTo(403);
    }

    @Test
    void theSignInLeadsBackToTheChosenSlot() {
        var browser = browser();
        var asked = browser.follow("app://self/slots?date=2026-01-16#link=self:goQuestionnaire?time=09%3A00");
        assertThat(asked.location()).endsWith("/login");
        assertThat(signIn(browser, ActingUser.NAKAMURA)).isEqualTo("/questionnaire");

        assertThat(signIn(browser(), ActingUser.NAKAMURA)).isEqualTo("/my-bookings");
        assertThat(signIn(browser(), ActingUser.RECEPTION)).isEqualTo("/day");
    }

    @Test
    void theIconOfABrowserStartsNoSession() throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            var answer = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/favicon.ico")).build(), HttpResponse.BodyHandlers.discarding());

            assertThat(answer.statusCode()).isEqualTo(404);
            assertThat(answer.headers().allValues("Set-Cookie")).isEmpty();
        }
    }

    @Test
    void theHeaderLeadsToWhatTheUserMayOpen() {
        assertThat(html(browser().send("GET", "/slots", Map.of())).select("header").text()).isEqualTo("さくら診療所 予約 ログイン");
        assertThat(html(signedIn(ActingUser.NAKAMURA).send("GET", "/slots", Map.of())).select("header").text())
                .isEqualTo("さくら診療所 予約 自分の予約 中村優 ログアウト");
        assertThat(html(signedIn(ActingUser.RECEPTION).send("GET", "/slots", Map.of())).select("header").text())
                .isEqualTo("さくら診療所 予約 受付 受付 小川 ログアウト");
    }

    /** Whoever may not see a page is not shown a part of it either. */
    @Test
    void aRefusalNamesNobody() {
        for (var path : List.of("/booking?bookingId=" + AbstractStoryTest.TAKAHASHIS, "/day")) {
            assertThat(signedIn(ActingUser.NAKAMURA).send("GET", path, Map.of()).view()).doesNotContain("高橋").doesNotContain("佐藤");
        }
    }
}
