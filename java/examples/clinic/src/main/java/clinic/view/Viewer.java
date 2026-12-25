package clinic.view;

import bear.resource.ResourceException;
import clinic.domain.CurrentUser;
import clinic.domain.User;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Who looks at the page, to show them their own links. The resources do the refusing. */
@Component
public class Viewer {
    private final CurrentUser currentUser;

    Viewer(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    /** Null for someone who is not signed in. */
    public @Nullable User getUser() {
        try {
            return currentUser.get();
        } catch (ResourceException e) {
            return null;
        }
    }
}
