package event.domain;

import bear.mediaquery.DbQuery;

public interface OrganizerCommand {
    /** Changes nothing when the organizer already has an identity. */
    @DbQuery("organizer_bind")
    int bind(int organizerId, String provider, String subject);
}
