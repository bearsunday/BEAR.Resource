package approval.resource.app;

import static bear.resource.Method.PUT;

import approval.domain.CurrentUser;
import approval.domain.RequestQuery;
import approval.security.ApproverOnly;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("app://self/approve-confirm")
class ApproveConfirmResource {
    record ApproveConfirm(String requestId, String title, int amount, String applicantName, String submittedAt) {
    }

    private final RequestQuery requests;
    private final CurrentUser currentUser;

    ApproveConfirmResource(RequestQuery requests, CurrentUser currentUser) {
        this.requests = requests;
        this.currentUser = currentUser;
    }

    /** @param submittedAt the submission the approver reviewed */
    @ApproverOnly
    @Link(rel = "doApproveRequest", href = "app://self/request-approve{?requestId,submittedAt}", method = PUT)
    @Link(rel = "goReview", href = "app://self/review{?requestId}")
    @JsonSchema("approveConfirm.json")
    Resource<ApproveConfirm> onGet(String requestId, String submittedAt) {
        var found = requests.item(requestId).filter(request -> request.awaits(currentUser.get()));
        if (found.isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        var request = found.get();
        if (!submittedAt.equals(request.submittedAt())) {
            return Problems.submittedAgain(requestId);
        }

        return Resource.ok(new ApproveConfirm(
                requestId, request.title(), request.amount(), request.applicantName(), submittedAt));
    }
}
