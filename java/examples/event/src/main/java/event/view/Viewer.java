package event.view;

import bear.resource.ResourceException;
import event.domain.CurrentOrganizer;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Who looks at the page. A template shows an organizer the way back to their own list; the resources do the refusing. */
@Component
public class Viewer {
    private final CurrentOrganizer currentOrganizer;

    Viewer(CurrentOrganizer currentOrganizer) {
        this.currentOrganizer = currentOrganizer;
    }

    /** Null for an attendee. */
    public @Nullable String getOrganizerName() {
        try {
            return currentOrganizer.get().name();
        } catch (ResourceException e) {
            return null;
        }
    }
}
