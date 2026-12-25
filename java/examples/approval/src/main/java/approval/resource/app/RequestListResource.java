package approval.resource.app;

import static bear.resource.Method.POST;

import approval.domain.CurrentUser;
import approval.domain.IdGenerator;
import approval.domain.MyRequest;
import approval.domain.RequestCommand;
import approval.domain.RequestQuery;
import approval.domain.Timestamp;
import approval.security.SignedIn;
import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;

@ResourceUri("app://self/requests")
class RequestListResource {
    record RequestList(int page, int lastPage, List<MyRequest> requests) {
    }

    record RequestRef(String requestId) {
    }

    private final RequestQuery requests;
    private final RequestCommand command;
    private final CurrentUser currentUser;
    private final IdGenerator ids;
    private final Timestamp timestamp;

    RequestListResource(
            RequestQuery requests, RequestCommand command, CurrentUser currentUser, IdGenerator ids, Timestamp timestamp) {
        this.requests = requests;
        this.command = command;
        this.currentUser = currentUser;
        this.ids = ids;
        this.timestamp = timestamp;
    }

    @SignedIn
    @Link(rel = "goRequest", href = "app://self/request{?requestId}")
    @Link(rel = "doCreateRequest", href = "app://self/requests", method = POST)
    @Link(rel = "goMyRequestList", href = "app://self/requests")
    @Link(rel = "goApprovalInbox", href = "app://self/inbox")
    @JsonSchema("requestList.json")
    Resource<RequestList> onGet(@Default("1") int page) {
        var user = currentUser.get();
        var found = requests.mine(user.id()).page(page);
        var list = Resource.ok(new RequestList(found.number(), found.last(), found.items()));

        return user.isApprover() ? list : list.withhold("goApprovalInbox");
    }

    @SignedIn
    @JsonSchema(value = "requestRef.json", params = "request_create.json")
    Resource<RequestRef> onPost(String title, String body, int amount) {
        var requestId = ids.next();
        command.add(requestId, currentUser.get().id(), title, body, amount, timestamp.now());

        return Resource.created("/request?requestId=" + requestId, new RequestRef(requestId));
    }
}
