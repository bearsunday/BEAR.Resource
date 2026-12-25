package event.domain;

import bear.mediaquery.DbQuery;
import java.util.List;
import java.util.Optional;

public interface ApplicationQuery {
    @DbQuery("application_item")
    Optional<Application> item(String applicationId);

    /** The id of the application of an email to an event. */
    @DbQuery("application_by_email")
    List<String> byEmail(String eventId, String email);

    /** First applied first. */
    @DbQuery("application_list")
    List<Applicant> list(String eventId);
}
