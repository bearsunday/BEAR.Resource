package lending.security;

import lending.domain.CurrentUser;
import org.springframework.stereotype.Component;

/** What {@link SignedIn} and {@link StaffOnly} ask. */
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

    public boolean isStaff() {
        return currentUser.get().isStaff();
    }
}
