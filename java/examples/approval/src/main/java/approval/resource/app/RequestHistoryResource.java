package approval.resource.app;

import approval.domain.CurrentUser;
import approval.domain.Decision;
import approval.domain.DecisionQuery;
import approval.domain.RequestQuery;
import approval.domain.Verdict;
import approval.security.SignedIn;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/request-history")
class RequestHistoryResource {
    record History(String requestId, List<Item> decisions) {
    }

    record Item(Verdict decision, String approverName, @Nullable String comment, String decidedAt) {
        static Item of(Decision decision) {
            return new Item(decision.decision(), decision.approverName(), decision.comment(), decision.decidedAt());
        }
    }

    private final RequestQuery requests;
    private final DecisionQuery decisions;
    private final CurrentUser currentUser;

    RequestHistoryResource(RequestQuery requests, DecisionQuery decisions, CurrentUser currentUser) {
        this.requests = requests;
        this.decisions = decisions;
        this.currentUser = currentUser;
    }

    /** The applicant sees it in every state, an approver while the request waits. */
    @SignedIn
    @Link(rel = "goRequest", href = "app://self/request{?requestId}")
    @Link(rel = "goReview", href = "app://self/review{?requestId}")
    @JsonSchema(value = "history.json", params = "request_id.json")
    Resource<History> onGet(String requestId) {
        var user = currentUser.get();
        var found = requests.item(requestId).filter(request -> request.isOpenTo(user));
        if (found.isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        var history = Resource.ok(new History(requestId, decisions.list(requestId).stream().map(Item::of).toList()));

        return history.withhold(found.get().isOf(user) ? "goReview" : "goRequest");
    }
}
