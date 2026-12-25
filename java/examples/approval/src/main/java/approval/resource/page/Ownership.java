package approval.resource.page;

import approval.domain.CurrentUser;
import approval.domain.RequestQuery;
import org.springframework.stereotype.Component;

/** Tells a page whether the reader is the applicant, which the request itself does not say. */
@Component
class Ownership {
    private final RequestQuery requests;
    private final CurrentUser currentUser;

    Ownership(RequestQuery requests, CurrentUser currentUser) {
        this.requests = requests;
        this.currentUser = currentUser;
    }

    public boolean isMine(String requestId) {
        return requests.item(requestId).filter(request -> request.isOf(currentUser.get())).isPresent();
    }
}
