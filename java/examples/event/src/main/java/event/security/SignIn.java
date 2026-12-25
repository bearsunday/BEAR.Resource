package event.security;

import event.domain.Organizer;
import event.domain.OrganizerCommand;
import event.domain.OrganizerQuery;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Finds who an identity of a provider is. The first sign-in binds the identity to the organizer of that email. */
@Component
class SignIn {
    private final OrganizerQuery organizers;
    private final OrganizerCommand command;

    SignIn(OrganizerQuery organizers, OrganizerCommand command) {
        this.organizers = organizers;
        this.command = command;
    }

    Optional<Organizer> as(String provider, String subject, String email) {
        var known = organizers.bySubject(provider, subject);
        if (known.isPresent()) {
            return known;
        }

        organizers.byEmail(email).ifPresent(organizer -> command.bind(organizer.id(), provider, subject));

        return organizers.bySubject(provider, subject);
    }
}
