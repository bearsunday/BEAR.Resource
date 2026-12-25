package approval.resource.app;

import approval.domain.CurrentUser;
import approval.domain.RequestCommand;
import approval.domain.RequestQuery;
import approval.security.SignedIn;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/request-edit")
class RequestEditResource {
    private final RequestQuery requests;
    private final RequestCommand command;
    private final CurrentUser currentUser;

    RequestEditResource(RequestQuery requests, RequestCommand command, CurrentUser currentUser) {
        this.requests = requests;
        this.command = command;
        this.currentUser = currentUser;
    }

    /** A null field was not sent and keeps its value. */
    @SignedIn
    @JsonSchema(params = "request_update.json")
    Resource<Void> onPut(String requestId, @Nullable String title, @Nullable String body, NewAmount amount) {
        if (requests.item(requestId).filter(request -> request.isOf(currentUser.get())).isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        if (command.update(requestId, title, body, amount.number()) == 0) {
            return requests.item(requestId)
                    .map(request -> Problems.<Void>notInThisState(request, "直せません"))
                    .orElseGet(() -> Problems.requestNotFound(requestId));
        }

        return Resource.seeOther("/request?requestId=" + requestId);
    }
}
