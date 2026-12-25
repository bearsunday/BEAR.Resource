package approval.resource.app;

import static bear.resource.Method.PUT;

import approval.domain.AttachmentQuery;
import approval.domain.CurrentUser;
import approval.domain.RequestQuery;
import approval.security.ApproverOnly;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import java.util.Objects;

@ResourceUri("app://self/review")
class ReviewResource {
    /** @param submittedAt the version a decision names */
    record Review(
            String requestId,
            String title,
            String body,
            int amount,
            String applicantName,
            String submittedAt,
            List<AttachmentItem> attachments) {
    }

    private final RequestQuery requests;
    private final AttachmentQuery attachments;
    private final CurrentUser currentUser;

    ReviewResource(RequestQuery requests, AttachmentQuery attachments, CurrentUser currentUser) {
        this.requests = requests;
        this.attachments = attachments;
        this.currentUser = currentUser;
    }

    @ApproverOnly
    @Link(rel = "goAttachment", href = "app://self/attachment{?attachmentId}")
    @Link(rel = "goApproveConfirm", href = "app://self/approve-confirm{?requestId,submittedAt}")
    @Link(rel = "doRejectRequest", href = "app://self/request-reject{?requestId,submittedAt}", method = PUT)
    @Link(rel = "doReturnRequest", href = "app://self/request-return{?requestId,submittedAt}", method = PUT)
    @Link(rel = "goHistory", href = "app://self/request-history{?requestId}")
    @Link(rel = "goApprovalInbox", href = "app://self/inbox")
    @JsonSchema(value = "review.json", params = "request_id.json")
    Resource<Review> onGet(String requestId) {
        return requests.item(requestId)
                .filter(request -> request.awaits(currentUser.get()))
                .map(request -> Resource.ok(new Review(
                        requestId,
                        request.title(),
                        request.body(),
                        request.amount(),
                        request.applicantName(),
                        Objects.requireNonNull(request.submittedAt()),
                        AttachmentItem.of(attachments.list(requestId)))))
                .orElseGet(() -> Problems.requestNotFound(requestId));
    }
}
