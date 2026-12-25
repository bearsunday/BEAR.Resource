package street;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.HttpStoryRunner.Page;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.ActiveProfiles;

/** What the pages show that a story does not check: tests/Http of the PHP application, and the boxes that are checked. */
@ActiveProfiles("fake")
class PageTest extends AbstractStreetTest {
    private static final String BAD_INPUT = "題名と本文を入れてください。題名は 50 文字まで、本文は 1,000 文字までです";
    private static final String NO_NOTICE = "そのお知らせは見つかりません";
    private static final String NO_SHOP = "そのお店は見つかりません";
    private static final String NO_PAGE = "そのページは見つかりません";
    private static final String FORBIDDEN = "この操作はできませんでした。画面を開き直して、もう一度お試しください";

    private HttpStoryRunner browser;

    @BeforeEach
    void open() {
        browser = browser("text/html");
    }

    private Page post(String path, Map<String, String> fields) {
        var sent = new LinkedHashMap<>(fields);
        sent.put("_csrf", Jsoup.parse(browser.follow("app://self/office-notices").view()).select("[name=_csrf]").attr("value"));

        return browser.send("POST", path, sent);
    }

    private static void assertRefused(Page page, int code, String sentence, String back) {
        assertThat(page.code()).as(page.view()).isEqualTo(code);
        var html = Jsoup.parse(page.view());
        assertThat(html.select("[role=alert]").text()).isEqualTo(sentence);
        assertThat(html.select("main a").attr("href")).isEqualTo(back);
        assertThat(page.view()).doesNotContain("Exception", "street.");
    }

    static List<Arguments> refusedForms() {
        return List.of(
                Arguments.of("/office-notices", Map.of("title", "", "body", "本文"), 400, BAD_INPUT),
                Arguments.of("/office-notices", Map.of("title", "   ", "body", "本文"), 400, BAD_INPUT),
                Arguments.of("/notice-edit", Map.of("noticeId", YEAR_END, "title", "題名", "body", "本".repeat(1001)), 400, BAD_INPUT),
                Arguments.of("/office-notices", Map.of(), 400, BAD_INPUT),
                Arguments.of("/office-notices", Map.of("title", "題名", "body", "本文", "shopIds", "abc"), 400, BAD_INPUT),
                Arguments.of("/office-notices", Map.of("title", "題名", "body", "本文", "shopIds[]", "99"), 400, NO_SHOP),
                Arguments.of("/office-notices", Map.of("title", "題名", "body", "本文", "shopIds[0]", "99"), 400, NO_SHOP),
                Arguments.of("/notice-edit", Map.of("noticeId", "no-such-notice", "title", "題名", "body", "本文"), 404, NO_NOTICE));
    }

    @ParameterizedTest
    @MethodSource("refusedForms")
    void aRefusedFormShowsTheSentenceAndTheWayBack(String path, Map<String, String> fields, int code, String sentence) {
        assertRefused(post(path, fields), code, sentence, "/office-notices");
    }

    static List<Arguments> refusedPages() {
        return List.of(
                Arguments.of("/notice", Map.of("noticeId", "no-such-notice"), 404, NO_NOTICE, "/notices"),
                Arguments.of("/office-notice", Map.of("noticeId", "no-such-notice"), 404, NO_NOTICE, "/office-notices"),
                Arguments.of("/shop", Map.of("shopId", "99"), 404, NO_SHOP, "/notices"),
                Arguments.of("/shop", Map.of("shopId", "abc"), 400, NO_PAGE, "/notices"),
                Arguments.of("/office-notices", Map.of("page", "abc"), 400, NO_PAGE, "/office-notices"),
                Arguments.of("/no-such-page", Map.of(), 404, NO_PAGE, "/notices"));
    }

    @ParameterizedTest
    @MethodSource("refusedPages")
    void aRefusedPageShowsTheSentenceAndTheWayBack(String path, Map<String, String> query, int code, String sentence, String back) {
        assertRefused(browser.send("GET", path, query), code, sentence, back);
    }

    @Test
    void everyFormNeedsItsToken() {
        for (var path : List.of("/office-notices", "/notice-edit", "/notice-delete")) {
            var fields = Map.of("noticeId", YEAR_END, "title", "題名", "body", "本文");
            assertRefused(browser.send("POST", path, fields), 403, FORBIDDEN, "/office-notices");
        }

        assertThat(browser.send("GET", "/notice", Map.of("noticeId", YEAR_END)).view()).contains("年末年始のお休み");
    }

    @Test
    void theApplicationOpensOnTheNoticeList() {
        var index = browser.send("GET", "/", Map.of());

        assertThat(index.code()).isEqualTo(303);
        assertThat(index.location()).isEqualTo("/notices");
    }

    @Test
    void theListShowsTheDateInJapanAndThePages() {
        var first = browser.send("GET", "/notices", Map.of()).view();
        assertThat(first).contains("<time class=\"postedAt\" datetime=\"2026-12-10T23:00:00Z\">2026年12月11日</time>", "次へ").doesNotContain("前へ");
        assertThat(Jsoup.parse(first).select(".NoticeList > ul > li")).hasSize(20);
        assertThat(Jsoup.parse(first).select(".wholeStreet").text()).startsWith("商店街全体");
        assertThat(browser.send("GET", "/notices", Map.of("page", "99")).view()).contains("前へ").doesNotContain("次へ");
        assertThat(browser.send("GET", "/shop", Map.of("shopId", "6")).view()).contains("このお店のお知らせはありません").doesNotContain("lastPage");
    }

    @Test
    void theBodyIsPlainTextWithItsLineBreaks() {
        var posted = post("/office-notices", Map.of("title", "<b>太字</b>", "body", "1 行目 <script>\n2 行目"));
        assertThat(posted.code()).isEqualTo(303);

        var view = browser.follow("app://self" + posted.location().replace("office-notice", "notice")).view();
        assertThat(view)
                .contains("<h1 class=\"title\">&lt;b&gt;太字&lt;/b&gt;</h1>")
                .contains("<p class=\"body\">1 行目 &lt;script&gt;<br>\n2 行目</p>");
    }

    @Test
    void theFormToEditHoldsTheNoticeAsItIs() {
        var form = Jsoup.parse(browser.send("GET", "/office-notice", Map.of("noticeId", YEAR_END)).view()).selectFirst("form.doUpdateNotice");

        assertThat(form).isNotNull();
        assertThat(form.select("[name=title]").attr("value")).isEqualTo("年末年始のお休み");
        assertThat(form.select("textarea").text()).startsWith("12月31日（木）から");
        assertThat(form.select("[type=checkbox]")).hasSize(8);
        assertThat(form.select("[type=checkbox][checked]").eachAttr("value")).containsExactly("1", "2", "3");
        assertThat(form.select("[type=checkbox]").eachAttr("name")).containsOnly("shopIds");
    }

    @Test
    void everyCheckedShopIsSent() {
        var edited = browser.send("POST", "/notice-edit", Map.of(
                "noticeId", YEAR_END, "title", "題名", "body", "本文", "shopIds", List.of(4, 7),
                "_csrf", Jsoup.parse(browser.follow("app://self/office-notices").view()).select("[name=_csrf]").attr("value")));

        assertThat(edited.code()).isEqualTo(303);
        var form = Jsoup.parse(browser.send("GET", "/office-notice", Map.of("noticeId", YEAR_END)).view());
        assertThat(form.select("[type=checkbox][checked]").eachAttr("value")).containsExactly("4", "7");
    }
}
