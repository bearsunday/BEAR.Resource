package lending.domain;

import bear.mediaquery.DbQuery;
import java.time.LocalDate;
import java.util.Optional;

public interface UserQuery {
    @DbQuery("user_item")
    Optional<User> item(int id);

    /** How many loans the user has not returned in time. */
    @DbQuery("user_overdue")
    int overdue(int id, LocalDate today);
}
