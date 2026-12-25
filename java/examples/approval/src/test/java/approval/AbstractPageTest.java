package approval;

import static approval.AbstractStoryTest.APPROVED;
import static approval.AbstractStoryTest.DRAFT;
import static approval.AbstractStoryTest.FULL;
import static approval.AbstractStoryTest.PDF;
import static approval.AbstractStoryTest.RETURNED;
import static approval.AbstractStoryTest.SUBMITTED;
import static approval.AbstractStoryTest.TAROS_DRAFT;
import static approval.AbstractStoryTest.q;
import static approval.AbstractStoryTest.request;
import static approval.AbstractStoryTest.review;
import static org.assertj.core.api.Assertions.assertThat;

import approval.domain.SampleData;
import bear.resource.UploadedFile;
import bear.resource.story.HttpStoryRunner;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** The pages as a browser gets them: signed in, with the tokens of the forms. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class AbstractPageTest {
    static final String APP = "app://self";

    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    @BeforeEach
    void startAgain() {
        data.reset();
    }

    HttpStoryRunner browser() {
        return new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "text/html"));
    }

    HttpStoryRunner signedIn(String name) {
        var browser = browser();
        var login = browser.send("GET", "/login", Map.of());
        assertThat(login.code()).isEqualTo(200);
        var button = Jsoup.parse(login.view()).select("main button").stream()
                .filter(element -> element.text().equals(name)).findFirst().orElseThrow();
        var form = button.closest("form");
        var answer = browser.send("POST", "/login", Map.of(
                "email", form.select("[name=email]").attr("value"), "_csrf", form.select("[name=_csrf]").attr("value")));
        assertThat(answer.code()).isEqualTo(302);

        return browser;
    }

    static Document html(HttpStoryRunner.Page page) {
        return Jsoup.parse(page.view());
    }

    /** What every refusal shows: a sentence and the way back. */
    static void refused(HttpStoryRunner.Page page, int code, String sentence) {
        assertThat(page.code()).isEqualTo(code);
        assertThat(html(page).select("[role=alert]").text()).contains(sentence);
        assertThat(html(page).select("a.goMyRequestList").attr("href")).isEqualTo("/requests");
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

    @Test
    void withoutASignInEveryPageLeadsToTheLogin() {
        var page = browser().send("GET", "/requests", Map.of());

        assertThat(page.code()).isEqualTo(302);
        assertThat(page.location()).endsWith("/login");
    }

    @Test
    void theEntranceIsTheListOfOnesOwnRequests() {
        var hanako = signedIn("山田花子");
        assertThat(hanako.send("GET", "/", Map.of()).location()).endsWith("/requests");
        var page = html(hanako.send("GET", "/requests", Map.of()));

        assertThat(page.title()).isEqualTo("自分の稟議 - 稟議");
        assertThat(page.select(".userName").text()).isEqualTo("山田花子");
        assertThat(page.select(".goApprovalInbox")).isEmpty();
        assertThat(page.select("li .status").eachText()).hasSize(20).contains("下書き", "判断待ち", "承認", "却下", "差し戻し", "取り下げ");
        assertThat(page.select("li time").first().text()).isEqualTo("2026-01-15 12:42");
        assertThat(page.select("li time").first().attr("datetime")).isEqualTo("2026-01-15T03:42:58.467210Z");
        assertThat(html(hanako.send("GET", "/requests", Map.of("page", "2"))).select("li .title")).hasSize(8);
        assertThat(html(signedIn("佐藤太郎").send("GET", "/requests", Map.of())).select(".goApprovalInbox")).hasSize(1);
    }

    @Test
    void anEmptyListSaysSo() {
        assertThat(html(signedIn("渡辺真由").send("GET", "/requests", Map.of())).select(".empty").text()).isEqualTo("まだ稟議はありません");
    }

    @Test
    void aRequestGoesFromDraftToApproval() {
        var hanako = signedIn("山田花子");
        var made = hanako.follow(APP + "/requests#link=self:doCreateRequest?title=%s&body=%s&amount=1234567"
                .formatted(q("<b>椅子</b>"), q("1 行目\r\n2 行目")));
        assertThat(made.path()).isEqualTo("/request");
        var requestId = html(made).select("span.requestId").text();
        assertThat(html(made).select("h1.title").text()).isEqualTo("<b>椅子</b>");
        assertThat(html(made).select("dd.amount").text()).isEqualTo("1,234,567 円");
        assertThat(html(made).title()).startsWith("<b>椅子</b>");

        var attached = hanako.follow(APP + request(requestId, "self:doAttachFile"),
                Map.of("attachment", new UploadedFile("見積.pdf", "application/pdf", PDF)));
        assertThat(html(attached).select("a.goAttachment").text()).isEqualTo("見積.pdf");
        assertThat(html(attached).select(".size").text()).isEqualTo("1 KB");
        var file = hanako.send("GET", "/attachment", Map.of("attachmentId", html(attached).select(".attachmentId").text()));
        assertThat(file.contentType()).startsWith("application/pdf");

        var submitted = hanako.follow(APP + request(requestId, "self:doSubmitRequest"));
        assertThat(html(submitted).select("dd.status").text()).isEqualTo("判断待ち");

        var taro = signedIn("佐藤太郎");
        var confirm = taro.follow(APP + review(requestId, "self:goApproveConfirm"));
        assertThat(html(confirm).select("dd.title").text()).isEqualTo("<b>椅子</b>");
        assertThat(html(confirm).select("dd.amount").text()).isEqualTo("1,234,567 円");
        var inbox = taro.follow(APP + review(requestId, "self:goApproveConfirm", "self:doApproveRequest?comment=" + q("よいです")));
        assertThat(inbox.path()).isEqualTo("/inbox");

        var history = html(hanako.follow(APP + request(requestId, "self:goHistory")));
        assertThat(history.select(".decision").text()).isEqualTo("承認");
        assertThat(history.select(".approverName").text()).isEqualTo("佐藤太郎");
        assertThat(history.select(".comment").text()).isEqualTo("よいです");
        assertThat(history.select("a.goRequest")).hasSize(1);
        assertThat(history.select("a.goReview")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        DRAFT + ", 'doAttachFile doDeleteRequest doSubmitRequest doUpdateRequest'",
        FULL + ", 'doDeleteRequest doSubmitRequest doUpdateRequest'",
        RETURNED + ", 'doAttachFile doSubmitRequest doUpdateRequest doWithdrawRequest'",
        SUBMITTED + ", doWithdrawRequest",
        APPROVED + ", ''",
    })
    void aRequestOffersWhatItsStateAllows(String requestId, String offered) {
        var page = html(signedIn("山田花子").follow(APP + request(requestId)));

        assertThat(String.join(" ", page.select("main form").eachAttr("class").stream().sorted().toList())).isEqualTo(offered);
    }

    @Test
    void anApproverIsOfferedNothingOnTheRequestOfAnother() {
        var page = html(signedIn("佐藤太郎").follow(APP + request(SUBMITTED)));

        assertThat(page.select("h1.title").text()).isNotEmpty();
        assertThat(page.select("main form")).isEmpty();
    }

    @Test
    void theHistoryLeadsBackToWhereOneCameFrom() {
        var taro = signedIn("佐藤太郎");
        var reviewed = html(taro.follow(APP + review(SUBMITTED, "self:goHistory")));
        assertThat(reviewed.select("a.goReview")).hasSize(1);
        assertThat(reviewed.select("a.goRequest")).isEmpty();
        assertThat(html(taro.follow(APP + request(TAROS_DRAFT, "self:goHistory"))).select("a.goRequest")).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({
        "self:doCreateRequest?title=&body=b&amount=1, 題名を入れてください",
        "self:doCreateRequest?title=t&body=+&amount=1, 内容を入れてください",
        "self:doCreateRequest?title=%E3%80%80&body=b&amount=1, 題名を入れてください",
        "self:doCreateRequest?title=t&body=b&amount=abc, 金額を入れてください",
        "self:doCreateRequest?title=t&body=b&amount=-1, 金額を入れてください",
        "self:doCreateRequest?title=&body=&amount=1, 題名を入れてください（50 文字まで） 内容を入れてください",
    })
    void badInputIsToldFieldByField(String step, String sentence) {
        refused(signedIn("山田花子").follow(APP + "/requests#link=" + step), 400, sentence);
    }

    @ParameterizedTest
    @CsvSource({"doRejectRequest, 却下の理由を入れてください", "doReturnRequest, 差し戻しの理由を入れてください"})
    void aRefusalWithoutAReasonIsToldSo(String rel, String sentence) {
        refused(signedIn("佐藤太郎").follow(APP + review(SUBMITTED, "self:" + rel + "?comment=")), 400, sentence);
    }

    @Test
    void refusalsAreShownWithTheWayBack() {
        var hanako = signedIn("山田花子");
        refused(hanako.send("GET", "/request", Map.of("requestId", TAROS_DRAFT)), 404, "その稟議は見つかりません");
        refused(hanako.send("GET", "/inbox", Map.of()), 403, "この画面は承認者だけが使えます");
        refused(hanako.send("GET", "/request", Map.of()), 400, "正しくありません");
        refused(hanako.send("GET", "/requests", Map.of("page", "x")), 400, "正しくありません");
        refused(hanako.send("GET", "/nothing", Map.of()), 404, "そのページは見つかりません");
        refused(hanako.follow(APP + request(DRAFT, "self:doAttachFile"),
                Map.of("attachment", new UploadedFile("a.txt", "text/plain", PDF))), 400, "PDF と画像");
        refused(hanako.follow(APP + request(DRAFT, "self:doAttachFile"), Map.of("attachment",
                new UploadedFile("a.pdf", "application/pdf", Arrays.copyOf(PDF, 10 * 1024 * 1024 + 1)))), 400, "10MB");
    }

    @Test
    void aFileFarTooLargeStillGetsAPage() {
        refused(signedIn("山田花子").follow(APP + request(DRAFT, "self:doAttachFile"), Map.of("attachment",
                new UploadedFile("a.pdf", "application/pdf", Arrays.copyOf(PDF, 25 * 1024 * 1024)))), 413, "10MB");
    }

    @Test
    void aReviewLeftOpenIsRefusedAfterItWasSubmittedAgain() {
        var taro = signedIn("佐藤太郎");
        var old = html(taro.follow(APP + review(SUBMITTED))).select("form.doRejectRequest").first();
        signedIn("鈴木一郎").follow(APP + review(SUBMITTED, "self:doReturnRequest?comment=x"));
        signedIn("山田花子").follow(APP + request(SUBMITTED, "self:doSubmitRequest"));

        refused(taro.send("POST", "/request-reject", Map.of(
                "requestId", SUBMITTED, "comment", "x",
                "submittedAt", old.select("[name=submittedAt]").attr("value"),
                "_csrf", old.select("[name=_csrf]").attr("value"))), 409, "この稟議は出し直されました。開き直して確かめてください");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/requests", "/request-submit", "/request-approve", "/logout"})
    void aFormWithoutItsTokenIsRefused(String path) {
        refused(signedIn("佐藤太郎").send("POST", path, Map.of("requestId", TAROS_DRAFT, "title", "t", "body", "b", "amount", "1")),
                403, "送信を確かめられませんでした");
    }

    @Test
    void afterTheLogoutNothingIsSeen() {
        var hanako = signedIn("山田花子");
        var token = html(hanako.send("GET", "/requests", Map.of())).select("header [name=_csrf]").attr("value");

        assertThat(hanako.send("POST", "/logout", Map.of("_csrf", token)).location()).endsWith("/login");
        assertThat(hanako.send("GET", "/requests", Map.of()).code()).isEqualTo(302);
    }

    @Test
    void onlyTheSamplePeopleSignIn() {
        var browser = browser();
        var token = html(browser.send("GET", "/login", Map.of())).select("[name=_csrf]").first().attr("value");

        assertThat(browser.send("POST", "/login", Map.of("email", "x@example.com", "_csrf", token)).location()).endsWith("/login?error");
        assertThat(browser.send("GET", "/requests", Map.of()).code()).isEqualTo(302);
    }
}
