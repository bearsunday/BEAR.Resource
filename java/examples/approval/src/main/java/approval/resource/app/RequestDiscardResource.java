package approval.resource.app;

import approval.domain.CurrentUser;
import approval.domain.RequestCommand;
import approval.domain.RequestQuery;
import approval.security.SignedIn;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/request-discard")
class RequestDiscardResource {
    private final RequestQuery requests;
    private final RequestCommand command;
    private final CurrentUser currentUser;

    RequestDiscardResource(RequestQuery requests, RequestCommand command, CurrentUser currentUser) {
        this.requests = requests;
        this.command = command;
        this.currentUser = currentUser;
    }

    /** The SQL deletes from two tables, hence the transaction. */
    @SignedIn
    @Transactional
    @JsonSchema(params = "request_id.json")
    Resource<Void> onDelete(String requestId) {
        if (requests.item(requestId).filter(request -> request.isOf(currentUser.get())).isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        if (command.delete(requestId) == 0) {
            return requests.item(requestId)
                    .map(request -> Problems.<Void>notInThisState(request, "捨てられません"))
                    .orElseGet(() -> Problems.requestNotFound(requestId));
        }

        return Resource.seeOther("/requests");
    }
}
