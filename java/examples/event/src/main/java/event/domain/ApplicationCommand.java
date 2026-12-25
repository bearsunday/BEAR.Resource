package event.domain;

import bear.mediaquery.DbQuery;

public interface ApplicationCommand {
    /** A second application of the same email to the same event throws a DataAccessException. */
    @DbQuery("application_add")
    void add(String applicationId, String eventId, String attendeeName, String email, String appliedAt);

    /** The name and the email go with the row. */
    @DbQuery("application_delete")
    int delete(String applicationId);
}
