package approval.domain;

import bear.mediaquery.DbQuery;

public interface UserCommand {
    /** Changes nothing when the user already has an identity. */
    @DbQuery("user_bind")
    int bind(int userId, String provider, String subject);
}
