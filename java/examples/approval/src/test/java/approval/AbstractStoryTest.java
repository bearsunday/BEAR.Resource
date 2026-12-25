package approval;

import static approval.StoryWorld.HANAKO;
import static approval.StoryWorld.ICHIRO;
import static approval.StoryWorld.KEN;
import static approval.StoryWorld.MAYU;
import static approval.StoryWorld.TARO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import approval.domain.SampleData;
import approval.domain.User;
import bear.resource.Download;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import bear.resource.UploadedFile;
import com.jayway.jsonpath.JsonPath;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.json.JsonMapper;

/** The stories and their rules, by following the links of the app resources. */
@SpringBootTest
@Import(StoryWorld.class)
abstract class AbstractStoryTest {
    static final String DRAFT = "20f1a7f9-2b08-4d59-8a34-db81e553d85b";
    static final String RETURNED = "2d85aa35-3469-4f03-9f35-25dcb2bef991";
    static final String REJECTED = "0de968e6-fbf9-4828-8c1b-588620c87747";
    static final String APPROVED = "18fcf2eb-6b58-4e30-a1da-643a49fedea9";
    static final String WITHDRAWN = "8423da0c-f49f-4f46-a6ba-6cf2cc55571b";
    static final String SUBMITTED = "dc663db3-035c-450e-b46a-d447aebc2c14";
    static final String FULL = "c07dbb2b-1218-4890-8e0c-acd31818a643";
    static final String TAROS = "420b4959-6c2d-4a21-a7b0-f44d66d9b72c";
    static final String TAROS_DRAFT = "0037b2d5-220d-41d9-b01b-1fd6084dacd7";
    static final byte[] PDF = "%PDF-1.4\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private SampleData data;

    @Autowired
    StoryWorld.Actor actor;

    @Autowired
    private StoryWorld.TickingClock clock;

    @Autowired
    private StoryWorld.SequentialIds ids;

    @Autowired
    private JsonMapper json;

    private ResourceClient client;

    @BeforeEach
    void startAgain() {
        data.reset();
        clock.reset();
        ids.reset();
        client = new ResourceClient(registry, options.declared(ResourceObserver.NONE));
    }

    /** Opens the uri and follows the links in it. */
    Response as(User user, String uri) {
        actor.is(user);

        return client.get("app://self" + uri);
    }

    Response as(User user, String uri, UploadedFile file) {
        actor.is(user);

        return client.request(Method.GET, "app://self" + uri, Map.of(), Map.of("attachment", file));
    }

    <T> T value(Response response, String path) {
        return JsonPath.read(json.writeValueAsString(response.content()), path);
    }

    void refused(Response response, int code, String message) {
        assertThat(response.code()).isEqualTo(code);
        assertThat(this.<String>value(response, "$.message")).contains(message);
    }

    void badInput(User user, String uri, String field) {
        assertThatThrownBy(() -> as(user, uri))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400))
                .hasMessageContaining(field);
    }

    static String q(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /** From one's own list to the request and on. */
    static String request(String requestId, String... steps) {
        return "/requests#link=self:goRequest?requestId=" + requestId + (steps.length == 0 ? "" : "," + String.join(",", steps));
    }

    /** From the inbox to the review and on. */
    static String review(String requestId, String... steps) {
        return "/inbox#link=self:goReview?requestId=" + requestId + (steps.length == 0 ? "" : "," + String.join(",", steps));
    }

    static String judge(String path, String requestId, String submittedAt, String comment) {
        return "app://self/request-" + path + "?requestId=" + requestId + "&submittedAt=" + submittedAt + "&comment=" + q(comment);
    }

    Response put(User user, String uri) {
        actor.is(user);

        return client.request(Method.PUT, uri);
    }

    // Draft

    @Test
    void anApplicantDraftsARequest() {
        var made = as(HANAKO, "/requests#link=self:doCreateRequest?title=%s&body=%s&amount=1000".formatted(q("椅子"), q("古いため")));

        assertThat(made.uri().path()).isEqualTo("/request");
        assertThat(this.<String>value(made, "$.status")).isEqualTo("draft");
        assertThat(this.<String>value(made, "$.title")).isEqualTo("椅子");
        assertThat(this.<String>value(made, "$.applicantName")).isEqualTo("山田花子");
        assertThat(this.<Object>value(made, "$.submittedAt")).isNull();
        assertThat(this.<Object>value(made, "$.comment")).isNull();
        assertThat(this.<String>value(as(HANAKO, "/requests"), "$.requests[0].title")).isEqualTo("椅子");
    }

    @Test
    void theAnswerToADraftIsCreatedWithItsLocation() {
        actor.is(HANAKO);
        var made = client.request(Method.POST, "app://self/requests", Map.of("title", "t", "body", "b", "amount", 0));

        assertThat(made.code()).isEqualTo(201);
        assertThat(made.resource().location()).isEqualTo("/request?requestId=" + value(made, "$.requestId"));
    }

    @Test
    void theLimitsOfADraftAreAccepted() {
        var made = as(HANAKO, "/requests#link=self:doCreateRequest?title=%s&body=%s&amount=1000000000"
                .formatted(q("題".repeat(50)), q("𠮷".repeat(1000))));

        assertThat(made.code()).isEqualTo(200);
        assertThat(this.<Integer>value(made, "$.amount")).isEqualTo(1_000_000_000);
    }

    @ParameterizedTest
    @CsvSource({
        "'',b,1,title", "' ',b,1,title", "t,'',1,body", "t,' ',1,body",
        "t,b,-1,amount", "t,b,1000000001,amount", "t,b,1.5,amount", "t,b,'',amount", "t,b,x,amount", "t,b,99999999999,amount",
    })
    void aDraftOutsideTheRulesIsRefused(String title, String body, String amount, String field) {
        badInput(HANAKO, "/requests#link=self:doCreateRequest?title=%s&body=%s&amount=%s".formatted(q(title), q(body), amount), field);
    }

    @Test
    void aTitleOrABodyTooLongIsRefused() {
        badInput(HANAKO, "/requests#link=self:doCreateRequest?title=%s&body=b&amount=1".formatted(q("題".repeat(51))), "title");
        badInput(HANAKO, "/requests#link=self:doCreateRequest?title=t&body=%s&amount=1".formatted(q("内".repeat(1001))), "body");
        badInput(HANAKO, "/requests#link=self:doCreateRequest?body=b&amount=1", "title");
    }

    // Edit

    @ParameterizedTest
    @ValueSource(strings = {DRAFT, RETURNED})
    void anEditKeepsTheFieldsLeftAlone(String requestId) {
        var before = as(HANAKO, request(requestId));
        var edited = as(HANAKO, request(requestId, "self:doUpdateRequest?amount=0"));

        assertThat(this.<Integer>value(edited, "$.amount")).isZero();
        assertThat(this.<String>value(edited, "$.title")).isEqualTo(value(before, "$.title"));
        assertThat(this.<String>value(edited, "$.body")).isEqualTo(value(before, "$.body"));
        assertThat(this.<String>value(edited, "$.status")).isEqualTo(value(before, "$.status"));
    }

    @ParameterizedTest
    @CsvSource({SUBMITTED + ",提出済みなので直せません", APPROVED + ",承認済み", REJECTED + ",却下済み", WITHDRAWN + ",取り下げ済み"})
    void anythingElseCannotBeEdited(String requestId, String state) {
        refused(as(HANAKO, request(requestId, "self:doUpdateRequest?title=x")), 409, state);
        assertThat(this.<String>value(as(HANAKO, request(requestId)), "$.title")).isNotEqualTo("x");
    }

    @Test
    void anEditCannotEmptyAField() {
        badInput(HANAKO, request(DRAFT, "self:doUpdateRequest?title="), "title");
        badInput(HANAKO, request(DRAFT, "self:doUpdateRequest?amount="), "amount");
    }

    // Attach

    @ParameterizedTest
    @ValueSource(strings = {DRAFT, RETURNED})
    void anApplicantAttachesAFileAndOpensIt(String requestId) {
        var attached = as(HANAKO, request(requestId, "self:doAttachFile"), new UploadedFile("C:\\docs\\見積 1.pdf", "application/pdf", PDF));
        List<Map<String, Object>> files = value(attached, "$.attachments");

        assertThat(files.getLast())
                .containsEntry("fileName", "見積 1.pdf").containsEntry("mediaType", "application/pdf").containsEntry("size", PDF.length);
        var opened = as(HANAKO, request(requestId, "self:goAttachment?attachmentId=" + files.getLast().get("attachmentId")));
        assertThat(opened.content()).isInstanceOfSatisfying(Download.class, file -> {
            assertThat(file.content()).isEqualTo(PDF);
            assertThat(file.fileName()).isEqualTo("見積 1.pdf");
        });
    }

    @Test
    void aSixthFileIsRefused() {
        assertThat(this.<List<?>>value(as(HANAKO, request(FULL)), "$.attachments")).hasSize(5);
        refused(as(HANAKO, request(FULL, "self:doAttachFile"), new UploadedFile("f.pdf", "application/pdf", PDF)), 409, "5 つまで");
    }

    @Test
    void aFileOfAnotherTypeOrSizeIsRefused() {
        var attach = request(DRAFT, "self:doAttachFile");
        var tooLarge = java.util.Arrays.copyOf(PDF, 10 * 1024 * 1024 + 1);

        refused(as(HANAKO, attach, new UploadedFile("a.svg", "image/svg+xml", "<svg/>".getBytes(StandardCharsets.UTF_8))), 400, "PDF と画像");
        refused(as(HANAKO, attach, new UploadedFile("a.png", "image/png", PDF)), 400, "PDF と画像");
        refused(as(HANAKO, attach, new UploadedFile("a.pdf", "application/pdf", tooLarge)), 400, "10MB");
        refused(as(HANAKO, attach, new UploadedFile("a.pdf", "application/pdf", new byte[0])), 400, "選んで");
        refused(as(HANAKO, attach), 400, "選んで");
        assertThat(as(HANAKO, attach, new UploadedFile("a.pdf", "application/pdf",
                java.util.Arrays.copyOf(PDF, 10 * 1024 * 1024))).code()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {SUBMITTED, APPROVED, REJECTED, WITHDRAWN})
    void nothingIsAttachedToAnythingElse(String requestId) {
        refused(as(HANAKO, request(requestId, "self:doAttachFile"), new UploadedFile("f.pdf", "application/pdf", PDF)), 409, "添えられません");
    }

    // Discard

    @Test
    void aDiscardedDraftAndItsFilesAreGone() {
        String file = value(as(HANAKO, request(DRAFT)), "$.attachments[0].attachmentId");
        var list = as(HANAKO, request(DRAFT, "self:doDeleteRequest"));

        assertThat(list.uri().path()).isEqualTo("/requests");
        assertThat(this.<List<String>>value(list, "$.requests[*].requestId")).doesNotContain(DRAFT);
        refused(as(HANAKO, "/request?requestId=" + DRAFT), 404, "見つかりません");
        refused(as(HANAKO, "/attachment?attachmentId=" + file), 404, "見つかりません");
    }

    @ParameterizedTest
    @ValueSource(strings = {SUBMITTED, RETURNED, APPROVED, REJECTED, WITHDRAWN})
    void onlyADraftIsDiscarded(String requestId) {
        refused(as(HANAKO, request(requestId, "self:doDeleteRequest")), 409, "捨てられません");
        assertThat(as(HANAKO, request(requestId)).code()).isEqualTo(200);
    }

    // Submit

    @Test
    void aSubmittedRequestWaitsInTheInboxWithItsTime() {
        var submitted = as(HANAKO, request(DRAFT, "self:doSubmitRequest"));

        assertThat(this.<String>value(submitted, "$.status")).isEqualTo("submitted");
        assertThat(this.<String>value(submitted, "$.submittedAt")).isEqualTo("2026-01-16T00:01:00.000001Z");
        assertThat(this.<List<String>>value(as(ICHIRO, "/inbox#link=self:goApprovalInbox?page=99"), "$.requests[*].requestId"))
                .last().isEqualTo(DRAFT);
    }

    @Test
    void submittingTwiceKeepsTheFirstTime() {
        var submitted = as(HANAKO, request(DRAFT, "self:doSubmitRequest", "self:doSubmitRequest"));

        assertThat(this.<String>value(submitted, "$.submittedAt")).isEqualTo("2026-01-16T00:01:00.000001Z");
    }

    @Test
    void submittingAReturnedRequestRenewsTheTime() {
        assertThat(this.<String>value(as(HANAKO, request(RETURNED, "self:doSubmitRequest")), "$.submittedAt"))
                .isEqualTo("2026-01-16T00:01:00.000001Z");
    }

    @ParameterizedTest
    @ValueSource(strings = {APPROVED, REJECTED, WITHDRAWN})
    void whatIsOverIsNotSubmitted(String requestId) {
        refused(as(HANAKO, request(requestId, "self:doSubmitRequest")), 409, "提出できません");
    }

    // Withdraw

    @ParameterizedTest
    @ValueSource(strings = {SUBMITTED, RETURNED, WITHDRAWN})
    void aWithdrawnRequestLeavesTheInboxAndStaysInTheList(String requestId) {
        assertThat(this.<String>value(as(HANAKO, request(requestId, "self:doWithdrawRequest", "self:doWithdrawRequest")), "$.status"))
                .isEqualTo("withdrawn");
        assertThat(this.<List<String>>value(as(HANAKO, "/requests"), "$.requests[*].requestId")).contains(requestId);
        refused(as(ICHIRO, review(requestId)), 404, "見つかりません");
        refused(as(HANAKO, request(requestId, "self:doSubmitRequest")), 409, "提出できません");
    }

    @ParameterizedTest
    @ValueSource(strings = {DRAFT, APPROVED, REJECTED})
    void nothingElseIsWithdrawn(String requestId) {
        refused(as(HANAKO, request(requestId, "self:doWithdrawRequest")), 409, "取り下げられません");
    }

    // My list

    @Test
    void theListHasEveryStateNewestFirst() {
        var first = as(HANAKO, "/requests");
        var second = as(HANAKO, "/requests#link=self:goMyRequestList?page=2");

        assertThat(this.<Integer>value(first, "$.lastPage")).isEqualTo(2);
        assertThat(this.<List<String>>value(first, "$.requests[*].status")).hasSize(20)
                .contains("draft", "submitted", "approved", "rejected", "returned", "withdrawn");
        assertThat(this.<String>value(first, "$.requests[0].requestId")).isEqualTo(SUBMITTED);
        assertThat(this.<List<?>>value(second, "$.requests")).hasSize(8);
        assertThat(this.<Integer>value(as(HANAKO, "/requests?page=99"), "$.page")).isEqualTo(2);
        assertThat(this.<Integer>value(as(HANAKO, "/requests?page=0"), "$.page")).isEqualTo(1);
    }

    @Test
    void theListOfSomeoneWithoutRequestsIsEmpty() {
        var list = as(MAYU, "/requests");

        assertThat(this.<List<?>>value(list, "$.requests")).isEmpty();
        assertThat(this.<Integer>value(list, "$.lastPage")).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({RETURNED + ",内容を詳しく書いてください。", REJECTED + ",予算の範囲を超えています。"})
    void theReasonIsSeenOnTheRequest(String requestId, String comment) {
        assertThat(this.<String>value(as(HANAKO, request(requestId)), "$.comment")).isEqualTo(comment);
    }

    @Test
    void someoneElsesRequestIsNotFound() {
        for (var step : List.of("doUpdateRequest", "doSubmitRequest", "doWithdrawRequest", "doDeleteRequest", "goHistory")) {
            refused(as(KEN, "/requests#link=self:goRequest?requestId=" + DRAFT), 404, "その稟議は見つかりません");
            var link = registry.get("app://self/request").links(Method.GET).stream()
                    .filter(it -> it.rel().equals(step)).findFirst().orElseThrow();
            actor.is(KEN);
            refused(client.request(link.method(), link.href().replaceAll("\\{.*", ""), Map.of("requestId", DRAFT)), 404, "その稟議は見つかりません");
        }

        refused(client.request(Method.POST, "app://self/request-attach", Map.of("requestId", DRAFT),
                Map.of("attachment", new UploadedFile("f.pdf", "application/pdf", PDF))), 404, "見つかりません");
        assertThat(this.<String>value(as(HANAKO, request(DRAFT)), "$.status")).isEqualTo("draft");
    }

    // Inbox and review

    @Test
    void theInboxHasWhatWaitsOldestFirstWithoutOnesOwn() {
        var first = as(TARO, "/requests#link=self:goApprovalInbox");
        List<String> times = value(first, "$.requests[*].submittedAt");

        assertThat(times).hasSize(20).isSorted();
        assertThat(this.<List<String>>value(as(TARO, "/inbox?page=2"), "$.requests[*].requestId")).doesNotContain(TAROS).contains(SUBMITTED);
        assertThat(this.<List<String>>value(as(ICHIRO, "/inbox?page=2"), "$.requests[*].requestId")).contains(TAROS);
        assertThat(this.<Map<String, Object>>value(first, "$.requests[0]"))
                .containsOnlyKeys("requestId", "title", "applicantName", "amount", "submittedAt");
    }

    @Test
    void anApproverReviewsARequestAndItsFiles() {
        var review = as(TARO, review(SUBMITTED));

        assertThat(this.<String>value(review, "$.applicantName")).isEqualTo("山田花子");
        assertThat(this.<Integer>value(review, "$.amount")).isEqualTo(21460);
        String file = value(review, "$.attachments[0].attachmentId");
        assertThat(as(TARO, review(SUBMITTED, "self:goAttachment?attachmentId=" + file)).content()).isInstanceOf(Download.class);
        refused(as(KEN, "/attachment?attachmentId=" + file), 404, "見つかりません");
        as(TARO, review(SUBMITTED, "self:goApproveConfirm", "self:doApproveRequest"));
        refused(as(TARO, "/attachment?attachmentId=" + file), 404, "見つかりません");
    }

    @ParameterizedTest
    @ValueSource(strings = {DRAFT, RETURNED, APPROVED, REJECTED, WITHDRAWN, TAROS, TAROS_DRAFT, "none"})
    void anApproverOpensOnlyWhatWaits(String requestId) {
        refused(as(TARO, review(requestId)), 404, "その稟議は見つかりません");
        refused(as(TARO, "/approve-confirm?submittedAt=x&requestId=" + requestId), 404, "その稟議は見つかりません");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/inbox", "/review?requestId=" + SUBMITTED, "/approve-confirm?submittedAt=x&requestId=" + SUBMITTED})
    void theScreensOfApproversAreForApprovers(String uri) {
        refused(as(KEN, uri), 403, "この画面は承認者だけが使えます");
    }

    @ParameterizedTest
    @ValueSource(strings = {"approve", "reject", "return"})
    void onlyAnApproverDecides(String path) {
        refused(put(KEN, judge(path, SUBMITTED, "x", "x")), 403, "この画面は承認者だけが使えます");
    }

    // Decide

    @Test
    void anApprovalIsConfirmedAndRecorded() {
        var confirm = as(TARO, review(SUBMITTED, "self:goApproveConfirm"));

        assertThat(this.<Map<String, Object>>value(confirm, "$")).containsEntry("title", "大阪出張の旅費精算").containsEntry("amount", 21460);
        var inbox = as(TARO, review(SUBMITTED, "self:goApproveConfirm", "self:doApproveRequest?comment="));
        assertThat(inbox.uri().path()).isEqualTo("/inbox");
        assertThat(this.<List<String>>value(as(TARO, "/inbox?page=2"), "$.requests[*].requestId")).doesNotContain(SUBMITTED);

        var request = as(HANAKO, request(SUBMITTED));
        assertThat(this.<String>value(request, "$.status")).isEqualTo("approved");
        assertThat(this.<Object>value(request, "$.comment")).isNull();
        var history = as(HANAKO, request(SUBMITTED, "self:goHistory"));
        assertThat(this.<List<String>>value(history, "$.decisions[*].decision")).containsExactly("returned", "approved");
        assertThat(this.<Map<String, Object>>value(history, "$.decisions[1]"))
                .containsEntry("approverName", "佐藤太郎").containsEntry("comment", null)
                .containsEntry("decidedAt", "2026-01-16T00:01:00.000001Z");
    }

    @ParameterizedTest
    @CsvSource({"doRejectRequest,rejected", "doReturnRequest,returned"})
    void aRefusalNeedsAReasonAndIsRecorded(String rel, String status) {
        badInput(TARO, review(SUBMITTED, "self:" + rel), "comment");
        badInput(TARO, review(SUBMITTED, "self:" + rel + "?comment="), "comment");
        badInput(TARO, review(SUBMITTED, "self:" + rel + "?comment=" + q("理".repeat(501))), "comment");
        assertThat(as(TARO, review(SUBMITTED, "self:" + rel + "?comment=" + q("理".repeat(500)))).code()).isEqualTo(200);

        var request = as(HANAKO, request(SUBMITTED));
        assertThat(this.<String>value(request, "$.status")).isEqualTo(status);
        assertThat(this.<String>value(request, "$.comment")).isEqualTo("理".repeat(500));
    }

    @Test
    void theCommentOfAnApprovalHasALimit() {
        badInput(TARO, review(SUBMITTED, "self:goApproveConfirm", "self:doApproveRequest?comment=" + q("理".repeat(501))), "comment");
    }

    @ParameterizedTest
    @ValueSource(strings = {"approve", "reject", "return"})
    void repeatingADecisionAddsNoHistoryAndAnotherDecisionIsRefused(String path) {
        String version = value(as(TARO, review(SUBMITTED)), "$.submittedAt");

        assertThat(put(TARO, judge(path, SUBMITTED, version, "a")).resource().location()).isEqualTo("/inbox");
        assertThat(put(ICHIRO, judge(path, SUBMITTED, version, "b")).code()).isEqualTo(303);
        for (var other : List.of("approve", "reject", "return")) {
            if (!other.equals(path)) {
                refused(put(ICHIRO, judge(other, SUBMITTED, version, "c")), 409, "今の状態ではできません");
            }
        }

        assertThat(this.<List<?>>value(as(HANAKO, request(SUBMITTED, "self:goHistory")), "$.decisions")).hasSize(2);
        assertThat(this.<String>value(as(HANAKO, request(SUBMITTED)), "$.comment")).isEqualTo("a");
    }

    @ParameterizedTest
    @ValueSource(strings = {"approve", "reject", "return"})
    void onesOwnRequestAndADraftAreNotThereToDecide(String path) {
        refused(put(TARO, judge(path, TAROS, "2026-01-15T05:57:29.503726Z", "x")), 404, "その稟議は見つかりません");
        refused(put(TARO, judge(path, DRAFT, "2026-01-15T05:57:29.503726Z", "x")), 404, "その稟議は見つかりません");
        refused(put(TARO, judge(path, "none", "2026-01-15T05:57:29.503726Z", "x")), 404, "その稟議は見つかりません");
    }

    @Test
    void aRequestSubmittedAgainAfterTheReviewIsReviewedAgain() {
        String seen = value(as(TARO, review(SUBMITTED)), "$.submittedAt");
        as(ICHIRO, review(SUBMITTED, "self:doReturnRequest?comment=x"));
        as(HANAKO, request(SUBMITTED, "self:doUpdateRequest?amount=999999", "self:doSubmitRequest"));

        refused(as(TARO, "/approve-confirm?requestId=" + SUBMITTED + "&submittedAt=" + seen), 409, "出し直されました");
        for (var path : List.of("approve", "reject", "return")) {
            refused(put(TARO, judge(path, SUBMITTED, seen, "x")), 409, "出し直されました");
        }

        assertThat(as(TARO, review(SUBMITTED, "self:goApproveConfirm", "self:doApproveRequest")).code()).isEqualTo(200);
        refused(put(TARO, judge("approve", SUBMITTED, seen, "x")), 409, "出し直されました");
    }

    @Test
    void aReturnedRequestIsEditedAndSubmittedAgainAndARejectedOneIsNot() {
        as(TARO, review(SUBMITTED, "self:doReturnRequest?comment=x"));
        assertThat(this.<String>value(as(HANAKO, request(SUBMITTED, "self:doUpdateRequest?title=y", "self:doSubmitRequest")), "$.status"))
                .isEqualTo("submitted");
        as(TARO, review(SUBMITTED, "self:doRejectRequest?comment=x"));
        refused(as(HANAKO, request(SUBMITTED, "self:doSubmitRequest")), 409, "却下済みなので提出できません");
    }

    // History

    @Test
    void theHistoryIsForTheApplicantAndForAnApproverWhileItWaits() {
        var history = as(ICHIRO, review(SUBMITTED, "self:goHistory"));

        assertThat(this.<List<String>>value(history, "$.decisions[*].decision")).containsExactly("returned");
        assertThat(as(ICHIRO, review(SUBMITTED, "self:goHistory", "self:goReview")).code()).isEqualTo(200);
        assertThat(as(HANAKO, request(APPROVED, "self:goHistory", "self:goRequest")).code()).isEqualTo(200);
        refused(as(ICHIRO, "/request-history?requestId=" + APPROVED), 404, "見つかりません");
        refused(as(KEN, "/request-history?requestId=" + SUBMITTED), 404, "見つかりません");
        assertThat(as(TARO, "/request-history?requestId=" + TAROS_DRAFT).code()).isEqualTo(200);
    }

    // Sign-in

    @Test
    void nobodyGetsAnythingWithoutSigningIn() {
        actor.is(null);
        for (var entry : registry.entries()) {
            if (entry.uri().startsWith("app://")) {
                for (var method : entry.handlers().keySet()) {
                    var input = Map.of("requestId", "x", "submittedAt", "x", "title", "t", "body", "b", "amount", "1", "comment", "c",
                            "attachmentId", "x");
                    assertThatThrownBy(() -> client.request(method, entry.uri(), input))
                            .as(method + " " + entry.uri())
                            .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(401));
                }
            }
        }
    }
}
