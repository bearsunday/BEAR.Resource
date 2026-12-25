package approval.resource.app;

import approval.domain.CurrentUser;
import approval.domain.PendingRequest;
import approval.domain.RequestQuery;
import approval.security.ApproverOnly;
import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;

@ResourceUri("app://self/inbox")
class InboxResource {
    record ApprovalInbox(int page, int lastPage, List<PendingRequest> requests) {
    }

    private final RequestQuery requests;
    private final CurrentUser currentUser;

    InboxResource(RequestQuery requests, CurrentUser currentUser) {
        this.requests = requests;
        this.currentUser = currentUser;
    }

    @ApproverOnly
    @Link(rel = "goReview", href = "app://self/review{?requestId}")
    @Link(rel = "goApprovalInbox", href = "app://self/inbox")
    @Link(rel = "goMyRequestList", href = "app://self/requests")
    @JsonSchema("approvalInbox.json")
    Resource<ApprovalInbox> onGet(@Default("1") int page) {
        var found = requests.pending(currentUser.get().id()).page(page);

        return Resource.ok(new ApprovalInbox(found.number(), found.last(), found.items()));
    }
}
