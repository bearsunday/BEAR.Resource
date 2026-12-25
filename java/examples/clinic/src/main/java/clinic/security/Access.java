package clinic.security;

import clinic.domain.CurrentUser;
import org.springframework.stereotype.Component;

/** What the annotations of this package ask. Throws the 401 of CurrentUser when nobody is signed in. */
@Component
class Access {
    private final CurrentUser currentUser;

    Access(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    public boolean isSignedIn() {
        currentUser.get();

        return true;
    }

    public boolean isPatient() {
        return currentUser.get().isPatient();
    }

    public boolean isReception() {
        return currentUser.get().isReception();
    }
}
