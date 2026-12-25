package approval.security;

import approval.domain.CurrentUser;
import org.springframework.stereotype.Component;

/** What {@link SignedIn} and {@link ApproverOnly} ask. */
@Component
class Access {
    private final CurrentUser currentUser;

    Access(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    /** Throws the 401 of CurrentUser when nobody is signed in. */
    public boolean isSignedIn() {
        currentUser.get();

        return true;
    }

    public boolean isApprover() {
        return currentUser.get().isApprover();
    }
}
