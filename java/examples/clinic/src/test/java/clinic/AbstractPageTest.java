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
        var page = html(browser().send("GET", "/slots", Map.of("date", "2026-01-16")));

        assertThat(page.select("time.date").text()).isEqualTo("2026-01-16 (金)");
        assertThat(page.select(".slot").eachText()).hasSize(12).startsWith("09:00", "09:30");
        assertThat(page.select(".slot.taken").eachText()).containsExactly("09:30");
        assertThat(page.select("a.goSlotList").eachAttr("href")).containsExactly("/slots?date=2026-01-15", "/slots?date=2026-01-19");
        assertThat(page.select("input[name=time][disabled]").eachAttr("value")).containsExactly("09:30");
    }

    @Test
    void theCopyShowsWhatWasWritten() {
        var page = html(browser().follow("app://self/slots?date=2026-01-16#link=self:doBook?time=09%3A00&patientName=%3Cb%3E&phone=090-2222-3333"));

        assertThat(page.select("dd").eachText()).containsExactly("2026-01-16 (金) 09:00", "<b>", "090-2222-3333", "予約");
    }

    @Test
    void aBookingOffersWhatItsStateAllows() {
        var today = html(browser().send("GET", "/day", Map.of()));
        assertThat(today.select("tbody tr").eachText()).containsExactly(
                "09:00 山田花子 090-1111-0001 終了", "10:30 鈴木一郎 090-1111-0002 来院 診察を終える", "14:00 佐藤健 090-1111-0003 予約 来院した");
        assertThat(html(browser().send("GET", "/day", Map.of("date", "2026-01-16"))).select("tbody form")).isEmpty();
        assertThat(html(browser().send("GET", "/booking", Map.of("bookingId", "b0c00002-3c1f-4d52-8a90-5b7e1f2a0002"))).select("form")).isEmpty();
        assertThat(html(browser().send("GET", "/slots", Map.of("date", "2026-02-16"))).select("form")).isEmpty();
    }

    @Test
    void whatIsMissingIsTold() {
        var page = browser().follow("app://self/slots?date=2026-01-16#link=self:doBook?patientName=%E3%80%80&phone=x");

        assertThat(page.code()).isEqualTo(400);
        assertThat(html(page).select("[role=alert] li").eachText()).contains("時間を選んでください");
    }

    @Test
    void aFormWithoutItsTokenIsRefused() {
        assertThat(browser().send("POST", "/booking-cancel", Map.of("bookingId", AbstractStoryTest.TAKAHASHIS)).code()).isEqualTo(403);
    }
}
