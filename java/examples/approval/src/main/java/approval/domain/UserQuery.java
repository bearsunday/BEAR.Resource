package approval.domain;

import bear.mediaquery.DbQuery;
import java.util.Optional;

public interface UserQuery {
    @DbQuery("user_by_subject")
    Optional<User> bySubject(String provider, String subject);

    /** Only someone who has not signed in yet. */
    @DbQuery("user_by_email")
    Optional<User> byEmail(String email);
}
