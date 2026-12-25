package approval.resource.app;

import static bear.resource.Method.DELETE;
import static bear.resource.Method.POST;
import static bear.resource.Method.PUT;

import approval.domain.AttachmentQuery;
import approval.domain.CurrentUser;
import approval.domain.Decision;
import approval.domain.DecisionQuery;
import approval.domain.RequestQuery;
import approval.domain.RequestStatus;
import approval.security.SignedIn;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/request")
class RequestResource {
    /** @param comment of the last decision */
    record RequestBody(
            String requestId,
            String title,
            String body,
            int amount,
            RequestStatus status,
            String applicantName,
            @Nullable String submittedAt,
            @Nullable String comment,
            List<AttachmentItem> attachments) {
    }

    private final RequestQuery requests;
    private final AttachmentQuery attachments;
    private final DecisionQuery decisions;
    private final CurrentUser currentUser;

    RequestResource(RequestQuery requests, AttachmentQuery attachments, DecisionQuery decisions, CurrentUser currentUser) {
        this.requests = requests;
        this.attachments = attachments;
        this.decisions = decisions;
        this.currentUser = currentUser;
    }

    @SignedIn
    @Link(rel = "goAttachment", href = "app://self/attachment{?attachmentId}")
    @Link(rel = "doUpdateRequest", href = "app://self/request-edit{?requestId}", method = PUT)
    @Link(rel = "doAttachFile", href = "app://self/request-attach{?requestId}", method = POST)
    @Link(rel = "doSubmitRequest", href = "app://self/request-submit{?requestId}", method = PUT)
    @Link(rel = "doWithdrawRequest", href = "app://self/request-withdraw{?requestId}", method = PUT)
    @Link(rel = "doDeleteRequest", href = "app://self/request-discard{?requestId}", method = DELETE)
    @Link(rel = "goHistory", href = "app://self/request-history{?requestId}")
    @Link(rel = "goMyRequestList", href = "app://self/requests")
    @JsonSchema(value = "request.json", params = "request_id.json")
    Resource<RequestBody> onGet(String requestId) {
        var user = currentUser.get();
        var found = requests.item(requestId).filter(request -> request.isOpenTo(user));
        if (found.isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        var request = found.get();

        var state = Resource.ok(new RequestBody(
                requestId,
                request.title(),
                request.body(),
                request.amount(),
                request.status(),
                request.applicantName(),
                request.submittedAt(),
                decisions.last(requestId).map(Decision::comment).orElse(null),
                AttachmentItem.of(attachments.list(requestId))));

        // What the status refuses stays a link: the stories follow it, to see the refusal
        return request.isOf(user) ? state
                : state.withhold("doUpdateRequest", "doAttachFile", "doSubmitRequest", "doWithdrawRequest", "doDeleteRequest");
    }
}
