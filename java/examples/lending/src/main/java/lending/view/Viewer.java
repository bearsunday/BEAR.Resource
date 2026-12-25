package lending.view;

import bear.resource.ResourceException;
import lending.domain.CurrentUser;
import lending.domain.User;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Who looks at the page. A template leaves out what they cannot do; the resources do the refusing. */
@Component
public class Viewer {
    private final CurrentUser currentUser;

    Viewer(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    /** Null before the sign-in. */
    public @Nullable User getUser() {
        try {
            return currentUser.get();
        } catch (ResourceException e) {
            return null;
        }
    }

    public boolean isStaff() {
        var user = getUser();

        return user != null && user.isStaff();
    }
}
