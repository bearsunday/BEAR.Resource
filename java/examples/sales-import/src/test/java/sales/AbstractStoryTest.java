package sales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static sales.StoryFixtures.HEADER;
import static sales.StoryFixtures.csv;
import static sales.StoryFixtures.fixture;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import bear.resource.UploadedFile;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import sales.batch.ImportRunner;
import sales.domain.ImportCommand;
import sales.domain.ImportFileQuery;
import sales.domain.SampleData;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The stories and rules of stories.md, following the links the resources declare. */
@SpringBootTest
@Import(StoryFixtures.class)
abstract class AbstractStoryTest {
    private static final String LIST = "app://self/imports";
    private static final String FINISHED = "6a210253-7398-4ec3-a349-f4c951571754";
    private static final String WAITING = "a7fd720b-0b22-4ef0-a814-2eb19faae8e3";
    private static final String RUNNING = "af70324f-8406-450f-9ee2-b3f9280f05a7";
    private static final String NOWHERE = "00000000-0000-4000-8000-999999999999";

    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private JsonMapper json;

    @Autowired
    private SampleData data;

    @Autowired
    private StoryFixtures.MovingClock clock;

    @Autowired
    private StoryFixtures.SequentialIds ids;

    @Autowired
    private StoryFixtures.Mailbox mailbox;

    @Autowired
    private ImportRunner runner;

    @Autowired
    private ImportCommand imports;

    @Autowired
    private ImportFileQuery files;

    private ResourceClient manager;

    @BeforeEach
    void startAgain() {
        data.reset();
        clock.reset();
        ids.reset();
        mailbox.reset();
        manager = new ResourceClient(registry, options.declared(ResourceObserver.NONE));
    }

    private Response follow(String uri) {
        return manager.get(uri);
    }

    private Response upload(UploadedFile file) {
        return manager.request(Method.GET, LIST + "#link=self:doUploadSales", Map.of(), Map.of("salesFile", file));
    }

    /** Uploads, runs the imports and reads the result again. */
    private JsonNode imported(UploadedFile file) {
        var id = body(upload(file)).path("importId").asString();
        runner.run();

        return body(follow(LIST + "#link=self:goImport?importId=" + id));
    }

    private JsonNode body(Response response) {
        return json.valueToTree(response.content());
    }

    private static void assertCounts(JsonNode item, int imported, int duplicate, int failed) {
        assertThat(List.of(item.path("importedCount").asInt(), item.path("duplicateCount").asInt(), item.path("failedCount").asInt()))
                .containsExactly(imported, duplicate, failed);
    }

    private long decemberTotal() {
        return body(follow("app://self/months#link=self:goMonth?month=2026-12")).path("monthTotal").asLong();
    }

    private static List<String> texts(JsonNode array, String name) {
        return array.values().stream().map(item -> item.path(name).asString()).toList();
    }

    // 売上の CSV を毎日上げる

    @Test
    void anUploadWaitsAndTheNextRunImportsIt() {
        var before = decemberTotal();

        var accepted = upload(fixture("sales-20261217-cafe.csv"));

        assertThat(accepted.code()).isEqualTo(200);
        assertThat(accepted.uri().path()).isEqualTo("/import");
        assertThat(body(accepted).path("importStatus").asString()).isEqualTo("waiting");
        assertThat(body(accepted).path("importedCount").isNull()).isTrue();
        assertThat(body(accepted).path("fileName").asString()).isEqualTo("sales-20261217-cafe.csv");
        assertThat(body(accepted).path("uploadedAt").asString()).isEqualTo("2026-12-18T01:01:00Z");
        assertThat(decemberTotal()).isEqualTo(before);

        assertThat(runner.run()).containsExactly(RUNNING, WAITING, "00000000-0000-4000-8000-000000000001");

        var result = body(follow(LIST + "#link=self:goImport?importId=00000000-0000-4000-8000-000000000001"));
        assertThat(result.path("importStatus").asString()).isEqualTo("finished");
        assertCounts(result, 3, 0, 0);
        assertThat(decemberTotal()).isEqualTo(before + 3070 + 7550 + 2020);
    }

    @Test
    void anUploadAnswersWithWhereItIs() {
        var response = manager.request(Method.POST, LIST, Map.of(), Map.of("salesFile", fixture("sales-20261215.csv")));

        assertThat(response.code()).isEqualTo(201);
        assertThat(response.resource().location()).isEqualTo("/import?importId=00000000-0000-4000-8000-000000000001");
        assertThat(body(response).path("importId").asString()).isEqualTo("00000000-0000-4000-8000-000000000001");
    }

    @Test
    void aFileUploadedTwiceIsCountedOnce() {
        assertCounts(imported(fixture("sales-20261217-cafe.csv")), 3, 0, 0);
        var total = decemberTotal();

        assertCounts(imported(fixture("sales-20261217-cafe.csv")), 0, 3, 0);
        assertThat(decemberTotal()).isEqualTo(total);
    }

    @Test
    void aFileSavedByExcelIsTheSameSales() {
        // 0001 became 1, 2026-12-15 became 2026/12/15 and 1200 became "1,200"; the last row is new.
        assertCounts(imported(fixture("sales-20261215-excel.csv")), 1, 6, 0);
    }

    @Test
    void aFileWithABomIsAccepted() {
        assertCounts(imported(new UploadedFile(
                "BOM.CSV", "application/vnd.ms-excel", ("\uFEFF" + HEADER + "2026-12-17,B1,1,紅茶,1,500\r\n").getBytes(StandardCharsets.UTF_8))), 1, 0, 0);
    }

    @Test
    void numbersAreComparedWithoutTheZerosInFront() {
        var result = imported(csv("2026-12-17,0912,01,紅茶,1,500\n2026-12-17,912,1,紅茶,1,500\n2026-12-17,A012,1,紅茶,1,500\n2026-12-17,A12,1,紅茶,1,500\n"));

        assertCounts(result, 3, 0, 1);
        assertThat(result.path("failedRows").path(0).path("rowNumber").asInt()).isEqualTo(3);
    }

    @ParameterizedTest
    @CsvSource({
        "sales.txt, notCsv, CSV のファイルではありません",
        "empty.csv, empty, ファイルが空です",
        "bad-header.csv, badHeader, 1 行目の見出しが違います",
    })
    void aFileThatIsNotASalesCsvIsRefused(String file, String reason, String message) {
        assertRefused(upload(fixture(file)), reason, message);
    }

    @Test
    void anUploadWithoutAFileIsRefused() {
        assertRefused(follow(LIST + "#link=self:doUploadSales"), "noFile", "ファイルが選ばれていません");
    }

    @Test
    void aFileWithTooManyRowsOrBytesIsRefused() {
        var row = "2026-12-17,1,1,紅茶,1,500\n";
        assertThat(upload(csv(row.repeat(10_000) + "\n")).code()).isEqualTo(200);
        assertRefused(upload(csv(row.repeat(10_001))), "tooLarge", "1 万行か 2MB を超えています。分けて上げてください");
        assertRefused(upload(csv("x".repeat(2 * 1024 * 1024))), "tooLarge", "1 万行か 2MB を超えています。分けて上げてください");
    }

    @Test
    void aFileThatIsNoTextIsRefused() {
        assertRefused(upload(new UploadedFile("a.csv", "text/csv", new byte[] {'P', 'K', 3, 4, (byte) 0xFF, (byte) 0xFF})),
                "notCsv", "CSV のファイルではありません");
    }

    private void assertRefused(Response response, String reason, String message) {
        assertThat(response.code()).isEqualTo(400);
        assertThat(body(response).path("reason").asString()).isEqualTo(reason);
        assertThat(body(response).path("message").asString()).startsWith(message);
        assertThat(texts(body(follow(LIST)).path("imports"), "importId")).doesNotContain("00000000-0000-4000-8000-000000000002");
    }

    @Test
    void theListShowsTheLatestUploadFirstTwentyOnAPage() {
        var first = body(follow(LIST));
        assertThat(first.path("page").asInt()).isEqualTo(1);
        assertThat(first.path("lastPage").asInt()).isEqualTo(2);
        assertThat(first.path("imports").size()).isEqualTo(20);
        assertThat(texts(first.path("imports"), "importId")).startsWith(WAITING, RUNNING);
        assertThat(first.path("imports").path(0).path("failedCount").isNull()).isTrue();
        assertCounts(first.path("imports").path(3), 11, 0, 7);

        var second = body(follow(LIST + "#link=self:goImportList?page=2"));
        assertThat(second.path("imports").size()).isEqualTo(20);
        assertThat(texts(second.path("imports"), "fileName")).endsWith("sales-2025-04.csv");
        assertThat(body(follow(LIST + "?page=99")).path("page").asInt()).isEqualTo(2);
        assertThat(body(follow(LIST + "?page=0")).path("page").asInt()).isEqualTo(1);
    }

    // 月ごとの売上を見る

    @Test
    void theMonthsAreShownTheLatestFirstTwentyOnAPage() {
        var months = body(follow(LIST + "#link=self:goMonthList"));
        assertThat(months.path("lastPage").asInt()).isEqualTo(2);
        assertThat(texts(months.path("months"), "month")).hasSize(20).startsWith("2026-12", "2026-11").endsWith("2025-05");

        assertThat(texts(body(follow("app://self/months#link=self:goMonthList?page=2")).path("months"), "month"))
                .containsExactly("2025-04");
    }

    @Test
    void aMonthAddsUpItsProductsTheLargestAmountFirst() {
        var month = body(follow("app://self/months#link=self:goMonth?month=2026-11"));
        var amounts = month.path("products").values().stream().map(product -> product.path("amount").asLong()).toList();

        assertThat(amounts).isNotEmpty().isSortedAccordingTo((a, b) -> Long.compare(b, a));
        assertThat(texts(month.path("products"), "productName")).doesNotHaveDuplicates();
        assertThat(month.path("monthTotal").asLong()).isEqualTo(amounts.stream().mapToLong(Long::longValue).sum());
        assertThat(texts(body(follow("app://self/months")).path("months"), "monthTotal").get(1))
                .isEqualTo(month.path("monthTotal").asString());
    }

    @Test
    void aReturnIsSubtractedAndTheDateOfTheSaleChoosesTheMonth() {
        imported(csv("2024/2/29,R1,1,紅茶,3,\"1,500\"\n2024-02-29,R2,1,紅茶,-1,-500\n2024-03-01,R3,1,紅茶,1,500\n"));

        var month = body(follow("app://self/month?month=2024-02"));
        assertThat(month.path("monthTotal").asInt()).isEqualTo(1000);
        assertThat(month.path("products").size()).isEqualTo(1);
        assertThat(month.path("products").path(0).path("quantity").asInt()).isEqualTo(2);
    }

    @Test
    void aMonthWithoutSalesIsNotFound() {
        var response = follow("app://self/month?month=1999-01");

        assertThat(response.code()).isEqualTo(404);
        assertThat(body(response).path("message").asString()).isEqualTo("その月の売上は見つかりません");
    }

    // 取り込めなかった行を知る

    @Test
    void theRowsThatFailedAreShownWithTheirReasonAndTheOthersAreImported() {
        var result = imported(fixture("bad-rows.csv"));

        assertCounts(result, 2, 0, 3);
        assertThat(texts(result.path("failedRows"), "rowNumber")).containsExactly("3", "4", "6");
        assertThat(texts(result.path("failedRows"), "rowText"))
                .containsExactly("2026-12-17,D0001,2,スコーン,0,0", "2026-12-17,D0002,1,ベーグル,1", "2026-12-17,D0002,1,ベーグル,1,380");
        assertThat(texts(result.path("failedRows"), "failReason"))
                .containsExactly("数量が 0 です。", "列が 6 つではありません。", "同じファイルの中で、同じ明細が 2 回目に出ました。");
    }

    @Test
    void theFixedFileImportsOnlyTheRowsThatWereFixed() {
        imported(fixture("bad-rows.csv"));

        assertCounts(imported(fixture("fixed-rows.csv")), 1, 2, 0);
    }

    // 取り込みを取り消す

    @Test
    void cancellingTakesOnlyItsOwnSalesOutOfTheMonth() {
        var before = decemberTotal();

        var list = follow(LIST + "#link=self:goImport?importId=" + FINISHED + ",self:doCancelImport");

        assertThat(list.code()).isEqualTo(200);
        assertThat(list.uri().path()).isEqualTo("/imports");
        assertThat(texts(body(list).path("imports"), "importId")).doesNotContain(FINISHED);
        assertThat(before - decemberTotal()).isPositive();
        assertThat(follow("app://self/import?importId=" + FINISHED).code()).isEqualTo(404);

        var again = manager.request(Method.DELETE, "app://self/import-cancel", Map.of("importId", FINISHED));
        assertThat(again.code()).isEqualTo(303);
        assertThat(again.resource().location()).isEqualTo("/imports");
    }

    @Test
    void theSameSalesCanBeImportedAgainAfterCancelling() {
        var id = imported(fixture("sales-20261217-cafe.csv")).path("importId").asString();
        var total = decemberTotal();

        follow("app://self/import?importId=" + id + "#link=self:doCancelImport");
        assertThat(decemberTotal()).isEqualTo(total - 2020);

        assertCounts(imported(fixture("sales-20261217-cafe.csv")), 3, 0, 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {WAITING, RUNNING})
    void anImportThatIsNotFinishedCannotBeCancelled(String importId) {
        var response = follow("app://self/import?importId=" + importId + "#link=self:doCancelImport");

        assertThat(response.code()).isEqualTo(409);
        assertThat(body(response).path("message").asString()).isEqualTo("取り込みが終わっていないので、取り消せません");
        assertThat(follow("app://self/import?importId=" + importId).code()).isEqualTo(200);
    }

    @Test
    void cancellingAnImportThatNeverWasIsTheSameAsCancellingItTwice() {
        assertThat(manager.request(Method.DELETE, "app://self/import-cancel", Map.of("importId", NOWHERE)).code()).isEqualTo(303);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "app://self/import?importId=x", "app://self/import", "app://self/month?month=2026-13", "app://self/month?month=2026-1", "app://self/imports?page=x",
    })
    void anInputOfTheWrongShapeIsRefused(String uri) {
        assertThatThrownBy(() -> follow(uri)).isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400));
    }

    // 取り込みの実行とお知らせ

    @Test
    void anImportCutOffStartsAgainFromTheFirstRow() {
        var id = body(upload(fixture("sales-20261217-cafe.csv"))).path("importId").asString();
        imports.start(id);

        assertThat(body(follow("app://self/import?importId=" + id)).path("importStatus").asString()).isEqualTo("running");
        assertThat(runner.run()).contains(id);
        assertCounts(body(follow("app://self/import?importId=" + id)), 3, 0, 0);
    }

    @Test
    void theFileIsKeptUntilTheImportIsFinished() {
        assertThat(files.item(WAITING)).isPresent();

        runner.run();

        assertThat(files.item(WAITING)).isEmpty();
        assertThat(runner.run()).isEmpty();
    }

    @Test
    void theManagerIsToldOncePerFile() {
        imported(fixture("sales-20261217-cafe.csv"));
        runner.run();

        assertThat(mailbox.mails).hasSize(3);
        assertThat(mailbox.mails.getLast().subject()).isEqualTo("売上の取り込みが終わりました");
        assertThat(mailbox.mails.getLast().body())
                .contains("sales-20261217-cafe.csv", "取り込んだ行: 3 行", "取り込み済みだった行: 0 行", "取り込めなかった行: 0 行")
                .contains("https://sales.example/import?importId=00000000-0000-4000-8000-000000000001");
    }

    @Test
    void theNoticeShowsTheFirstTenRowsThatFailed() {
        imported(csv("2026-12-17,E1,1,紅茶,0,0\n".repeat(12)));

        var mail = mailbox.mails.getLast();
        assertThat(mail.subject()).contains("取り込めなかった行があります");
        assertThat(mail.body()).contains("取り込めなかった行: 12 行", "2 行目: 数量が 0 です。", "11 行目: 数量が 0 です。").doesNotContain("12 行目");
    }

    @Test
    void anUndeliveredNoticeChangesNothingElse() {
        mailbox.down = true;
        assertCounts(imported(fixture("sales-20261217-cafe.csv")), 3, 0, 0);
        assertThat(files.item(WAITING)).isEmpty();

        mailbox.down = false;
        runner.run();
        assertThat(mailbox.mails).isEmpty();
    }

    // ALPS

    @Test
    void everyTransitionOfTheProfileIsALink() throws Exception {
        var declared = new HashSet<String>();
        registry.entries().stream()
                .filter(entry -> entry.uri().startsWith("app:"))
                .forEach(entry -> entry.handlers().keySet().forEach(method -> entry.links(method).forEach(link -> declared.add(link.rel()))));
        var alps = new ClassPathResource("alps.json").getContentAsString(StandardCharsets.UTF_8);
        var transitions = Pattern.compile("\"id\": \"((?:go|do)\\w+)\"").matcher(alps).results().map(match -> match.group(1)).toList();

        assertThat(declared).containsExactlyInAnyOrderElementsOf(transitions);
    }

    @Test
    void aShiftJisFileIsKeptAsUtf8() {
        var id = body(upload(new UploadedFile("sjis.csv", "text/csv", (HEADER + "2026-12-17,S1,1,紅茶①,1,500").getBytes(Charset.forName("windows-31j")))))
                .path("importId").asString();

        assertThat(files.item(id).orElseThrow().body()).endsWith("紅茶①,1,500");
    }
}
