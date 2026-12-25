package sales;

import static org.assertj.core.api.Assertions.assertThat;
import static sales.StoryFixtures.csv;
import static sales.StoryFixtures.fixture;

import bear.resource.UploadedFile;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The stories through the anchors and forms of the pages. */
class PageTest extends AbstractHttpTest {
    private static final String STALE = "この操作は受け付けられませんでした。画面を開き直してから、もう一度お試しください";
    private static final String BAD_INPUT = "入力が正しくありません。取り込みの一覧からやり直してください";
    private static final String TOO_LARGE = "1 万行か 2MB を超えています。分けて上げてください";

    @Override
    String accept() {
        return "text/html";
    }

    private static void assertRefused(bear.resource.story.HttpStoryRunner.Page page, int code, String sentence) {
        assertThat(page.code()).as(page.view()).isEqualTo(code);
        var html = Jsoup.parse(page.view());
        assertThat(html.select("[role=alert]").text()).startsWith(sentence);
        assertThat(html.select("main a.goImportList").attr("href")).isEqualTo("/imports");
        assertThat(page.view()).doesNotContain("Exception");
    }

    @Test
    void theApplicationOpensOnTheListOfImports() {
        var index = manager.send("GET", "/", Map.of());

        assertThat(index.code()).isEqualTo(303);
        assertThat(index.location()).isEqualTo("/imports");
    }

    @Test
    void anUploadShowsThatItWasAcceptedAndLaterTheResult() {
        var accepted = upload(fixture("bad-rows.csv"));
        assertThat(accepted.path()).startsWith("/import");
        assertThat(accepted.view()).contains("受け付けました", "2026-12-18 10:01").doesNotContain("failedCount", "doCancelImport");

        runner.run();

        var result = Jsoup.parse(manager.follow("app://self/imports#link=self:goImport?importId=" + UPLOADED).view());
        assertThat(result.select(".importedCount").text()).isEqualTo("2");
        assertThat(result.select(".failedCount").text()).isEqualTo("3");
        assertThat(result.select(".failReason").eachText())
                .containsExactly("数量が 0 です。", "列が 6 つではありません。", "同じファイルの中で、同じ明細が 2 回目に出ました。");
    }

    @Test
    void aFileWhoseRowsWereAllThereSaysSo() {
        upload(fixture("sales-20261215.csv"));
        runner.run();

        assertThat(manager.follow("app://self/import?importId=" + UPLOADED).view()).contains("このファイルの行は、すべて取り込み済みでした");
    }

    @Test
    void theListShowsTheStatusAndTheCountsOfWhatIsFinished() {
        var rows = Jsoup.parse(manager.follow("app://self/imports").view()).select("tbody tr");

        assertThat(rows).hasSize(20);
        assertThat(rows.get(0).select("td").eachText()).containsExactly("sales-20261217-takeout.csv", "2026-12-18 09:15", "待っている");
        assertThat(rows.get(1).select(".importStatus").text()).isEqualTo("取り込み中");
        assertThat(rows.get(3).select("td").eachText()).containsExactly("sales-20261216.csv", "2026-12-17 21:30", "終わった", "11", "0", "7");
        assertThat(rows.get(0).select("time").attr("datetime")).isEqualTo("2026-12-18T00:15:00Z");
        assertThat(manager.follow("app://self/imports#link=self:goImportList?page=2").view()).contains("sales-2025-04.csv", "前のページ").doesNotContain("次のページ");
    }

    @Test
    void theMonthsLeadToTheProducts() {
        var month = manager.follow("app://self/imports#link=self:goMonthList,self:goMonth?month=2026-12,self:goMonthList,self:goMonth?month=2026-11");

        assertThat(month.code()).isEqualTo(200);
        assertThat(Jsoup.parse(month.view()).select(".monthTotal").text()).matches("[0-9,]+ 円");
        assertThat(month.view()).contains("カフェラテ");
    }

    @Test
    void cancellingLeadsBackToTheList() {
        var list = manager.follow("app://self/imports#link=self:goImport?importId=" + FINISHED + ",self:doCancelImport");

        assertThat(list.code()).isEqualTo(200);
        assertThat(list.path()).startsWith("/imports");
        assertThat(list.view()).doesNotContain(FINISHED);
        assertRefused(manager.follow("app://self/import?importId=" + FINISHED), 404, "その取り込みは見つかりません");
    }

    @ParameterizedTest
    @ValueSource(strings = {WAITING, RUNNING})
    void anImportThatIsNotFinishedOffersNoCancelAndRefusesOne(String importId) {
        assertThat(manager.follow("app://self/import?importId=" + importId).view()).doesNotContain("doCancelImport");

        // A form that was open on another import, sent for this one.
        var refused = manager.follow("app://self/import?importId=" + FINISHED + "#link=self:doCancelImport?importId=" + importId);
        assertRefused(refused, 409, "取り込みが終わっていないので、取り消せません");
    }

    @Test
    void aCancelWithoutAGoodIdIsABadInput() {
        assertRefused(manager.follow("app://self/import?importId=" + FINISHED + "#link=self:doCancelImport?importId=x"), 400, BAD_INPUT);
    }

    @ParameterizedTest
    @CsvSource({"empty.csv, ファイルが空です", "bad-header.csv, 1 行目の見出しが違います", "sales.txt, CSV のファイルではありません"})
    void aRefusedFileSaysWhy(String file, String sentence) {
        assertRefused(upload(fixture(file)), 400, sentence);
    }

    @Test
    void aFormSentWithoutAFileSaysSo() {
        assertRefused(manager.follow("app://self/imports#link=self:doUploadSales"), 400, "ファイルが選ばれていません");
    }

    @ParameterizedTest
    @ValueSource(ints = {2 * 1024 * 1024 + 1, 4 * 1024 * 1024, 20 * 1024 * 1024})
    void aFileThatIsTooLargeSaysSoHoweverLargeItIs(int size) {
        assertRefused(upload(new UploadedFile("big.csv", "text/csv", new byte[size])), 400, TOO_LARGE);
    }

    @Test
    void aFormFromAnotherSiteIsRefused() {
        assertRefused(manager.send("POST", "/import-cancel", Map.of("importId", FINISHED)), 403, STALE);
        assertRefused(manager.send("POST", "/imports", Map.of()), 403, STALE);
        assertThat(manager.follow("app://self/import?importId=" + FINISHED).code()).isEqualTo(200);
    }

    @ParameterizedTest
    @CsvSource({
        "/import, importId, x, 400, " + BAD_INPUT,
        "/import, other, x, 400, " + BAD_INPUT,
        "/import, importId, 00000000-0000-4000-8000-999999999999, 404, その取り込みは見つかりません",
        "/month, month, 2026-13, 400, " + BAD_INPUT,
        "/month, month, 1999-01, 404, その月の売上は見つかりません",
        "/imports, page, x, 400, " + BAD_INPUT,
        "/no-such-page, id, 1, 404, ページが見つかりません",
    })
    void aRefusalShowsASentenceAndTheWayBack(String path, String name, String value, int code, String sentence) {
        assertRefused(manager.send("GET", path, Map.of(name, value)), code, sentence);
    }

    @Test
    void aLongResultStillOffersItsForm() {
        upload(csv("2026-12-17,<b>L1</b>,1,紅茶,0,0\n".repeat(3000)));
        runner.run();
        startWithoutASession();

        var page = manager.follow("app://self/import?importId=" + UPLOADED);
        assertThat(page.code()).isEqualTo(200);
        assertThat(Jsoup.parse(page.view()).select(".rowText")).hasSize(3000);
        assertThat(page.view()).doesNotContain("<b>L1").contains("_csrf");
    }

    private void startWithoutASession() {
        manager = new bear.resource.story.HttpStoryRunner(java.net.URI.create("http://localhost:" + port), Map.of("Accept", accept()));
    }
}
