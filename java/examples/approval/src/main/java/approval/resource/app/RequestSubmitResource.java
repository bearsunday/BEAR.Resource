package approval.resource.app;

import approval.domain.CurrentUser;
import approval.domain.RequestCommand;
import approval.domain.RequestQuery;
import approval.domain.RequestStatus;
import approval.domain.Timestamp;
import approval.security.SignedIn;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("app://self/request-submit")
class RequestSubmitResource {
    private final RequestQuery requests;
    private final RequestCommand command;
    private final CurrentUser currentUser;
    private final Timestamp timestamp;

    RequestSubmitResource(RequestQuery requests, RequestCommand command, CurrentUser currentUser, Timestamp timestamp) {
        this.requests = requests;
        this.command = command;
        this.currentUser = currentUser;
        this.timestamp = timestamp;
    }

    @SignedIn
    @JsonSchema(params = "request_id.json")
    Resource<Void> onPut(String requestId) {
        if (requests.item(requestId).filter(request -> request.isOf(currentUser.get())).isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        if (command.submit(requestId, timestamp.now()) == 0) {
            var now = requests.item(requestId);
            if (now.isEmpty()) {
                return Problems.requestNotFound(requestId);
            }

            if (now.get().status() != RequestStatus.SUBMITTED) {
                return Problems.notInThisState(now.get(), "提出できません");
            }
        }

        return Resource.seeOther("/request?requestId=" + requestId);
    }
}
