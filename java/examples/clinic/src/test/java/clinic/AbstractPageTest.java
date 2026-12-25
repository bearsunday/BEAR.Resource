package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import clinic.domain.SampleData;
import java.net.URI;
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

    static Document html(HttpStoryRunner.Page page) {
        return Jsoup.parse(page.view());
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var end = browser().run(story);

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
        var page = html(browser().follow("app://self/slots?date=2026-01-16#link=self:goQuestionnaire?time=09%3A00,self:doBook?patientName=%3Cb%3E&phone=090-2222-3333&symptoms=%E7%86%B1%0D%0A%3Ci%3E&medicine=%E3%80%80"));

        assertThat(page.select("dd").eachText()).containsExactly("2026-01-16 (金) 09:00", "桜井先生", "<b>", "090-2222-3333", "熱 <i>", "予約");
    }

    /** The links of a page are written by hand, so nothing but this notices one that forgets the doctor. */
    @Test
    void everyPageLeadsBackToTheSameDoctor() {
        var chosen = Map.of("doctorId", "2", "date", "2026-01-16", "time", "09:30");
        assertThat(html(browser().send("GET", "/slots", chosen)).select(".days a.goSlotList").eachAttr("href")).allMatch(href -> href.contains("doctorId=2"));
        assertThat(html(browser().send("GET", "/questionnaire", chosen)).select("main a.goSlotList").attr("href")).contains("doctorId=2");
        assertThat(html(browser().send("GET", "/booking", Map.of("bookingId", AbstractStoryTest.WATANABES))).select("main a.goSlotList").attr("href"))
                .contains("doctorId=2");
    }

    @Test
    void theQuestionnaireIsReadWithTheBooking() {
        assertThat(html(browser().send("GET", "/booking", Map.of("bookingId", AbstractStoryTest.SATOS))).select(".symptoms, .medicine").eachText())
                .containsExactly("昨日から喉が痛い", "花粉症の薬");
        assertThat(html(browser().send("GET", "/booking", Map.of("bookingId", AbstractStoryTest.TAKAHASHIS))).select(".symptoms, .medicine").eachText())
                .containsExactly("問診票はありません");
    }

    @Test
    void aBookingOffersWhatItsStateAllows() {
        var today = html(browser().send("GET", "/day", Map.of()));
        assertThat(today.select("tbody tr").eachText()).containsExactly(
                "09:00 桜井先生 山田花子 090-1111-0001 終了", "10:30 桜井先生 鈴木一郎 090-1111-0002 来院 診察を終える", "14:00 桜井先生 佐藤健 090-1111-0003 予約 来院した",
                "14:00 佐々木先生 渡辺結衣 090-1111-0007 予約 来院した");
        assertThat(html(browser().send("GET", "/day", Map.of("date", "2026-01-16"))).select("tbody form")).isEmpty();
        assertThat(html(browser().send("GET", "/booking", Map.of("bookingId", "b0c00002-3c1f-4d52-8a90-5b7e1f2a0002"))).select("form")).isEmpty();
        assertThat(html(browser().send("GET", "/slots", Map.of("date", "2026-02-16"))).select("form")).isEmpty();
    }

    @Test
    void whatIsMissingIsTold() {
        var page = browser().follow("app://self/slots?date=2026-01-16#link=self:goQuestionnaire?time=09%3A00,self:doBook?patientName=%E3%80%80&phone=x&symptoms=");

        assertThat(page.code()).isEqualTo(400);
        assertThat(html(page).select("[role=alert] li").eachText()).containsExactlyInAnyOrder(
                "名前を入れてください（50 文字まで）", "電話番号を入れてください（例: 090-1234-5678）", "今の症状を入れてください（500 文字まで）");
        assertThat(html(browser().follow("app://self/slots?date=2026-01-16#link=self:goQuestionnaire")).select("[role=alert]").text())
                .isEqualTo("時間を選んでください");
    }

    @Test
    void aFormWithoutItsTokenIsRefused() {
        assertThat(browser().send("POST", "/booking-cancel", Map.of("bookingId", AbstractStoryTest.TAKAHASHIS)).code()).isEqualTo(403);
    }
}
