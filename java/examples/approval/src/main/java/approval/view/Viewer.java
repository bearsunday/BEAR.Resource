package approval.view;

import approval.domain.CurrentUser;
import approval.domain.User;
import bear.resource.ResourceException;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Who looks at the page. A template shows an approver more links; the resources do the refusing. */
@Component
public class Viewer {
    private final CurrentUser currentUser;

    Viewer(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    /** Null on the error page of someone not signed in. */
    public @Nullable String getUserName() {
        var user = user();

        return user == null ? null : user.name();
    }

    public boolean isApprover() {
        var user = user();

        return user != null && user.isApprover();
    }

    private @Nullable User user() {
        try {
            return currentUser.get();
        } catch (ResourceException e) {
            return null;
        }
    }
}
