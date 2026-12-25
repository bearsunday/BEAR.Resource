package approval.resource.app;

import approval.domain.CurrentUser;
import approval.domain.RequestCommand;
import approval.domain.RequestQuery;
import approval.domain.RequestStatus;
import approval.security.SignedIn;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("app://self/request-withdraw")
class RequestWithdrawResource {
    private final RequestQuery requests;
    private final RequestCommand command;
    private final CurrentUser currentUser;

    RequestWithdrawResource(RequestQuery requests, RequestCommand command, CurrentUser currentUser) {
        this.requests = requests;
        this.command = command;
        this.currentUser = currentUser;
    }

    @SignedIn
    @JsonSchema(params = "request_id.json")
    Resource<Void> onPut(String requestId) {
        if (requests.item(requestId).filter(request -> request.isOf(currentUser.get())).isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        if (command.withdraw(requestId) == 0) {
            var now = requests.item(requestId);
            if (now.isEmpty()) {
                return Problems.requestNotFound(requestId);
            }

            if (now.get().status() != RequestStatus.WITHDRAWN) {
                return Problems.notInThisState(now.get(), "取り下げられません");
            }
        }

        return Resource.seeOther("/request?requestId=" + requestId);
    }
}
