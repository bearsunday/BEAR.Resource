package event.domain;

import bear.mediaquery.DbQuery;
import java.util.Optional;

public interface OrganizerQuery {
    @DbQuery("organizer_by_subject")
    Optional<Organizer> bySubject(String provider, String subject);

    /** Only someone who has not signed in yet. */
    @DbQuery("organizer_by_email")
    Optional<Organizer> byEmail(String email);
}
