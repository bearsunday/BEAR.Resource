package clinic.domain;

import bear.mediaquery.DbQuery;
import java.util.List;

public interface UserQuery {
    @DbQuery("user_list")
    List<User> list();
}
