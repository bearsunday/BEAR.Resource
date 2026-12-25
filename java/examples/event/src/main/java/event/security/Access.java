package event.security;

import event.domain.CurrentOrganizer;
import org.springframework.stereotype.Component;

/** What {@link OrganizerOnly} asks. */
@Component
class Access {
    private final CurrentOrganizer currentOrganizer;

    Access(CurrentOrganizer currentOrganizer) {
        this.currentOrganizer = currentOrganizer;
    }

    /** Throws the 401 of CurrentOrganizer when nobody is signed in. */
    public boolean isOrganizer() {
        currentOrganizer.get();

        return true;
    }
}
