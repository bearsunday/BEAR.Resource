package street.domain;

import bear.mediaquery.DbQuery;
import java.time.Instant;

public interface NoticeCommand {
    @DbQuery("notice_add")
    void add(String noticeId, String title, String body, Instant postedAt);

    /** Leaves the time the notice was posted as it is. */
    @DbQuery("notice_update")
    int update(String noticeId, String title, String body);

    /** Deletes the links to its shops too; the shops stay. */
    @DbQuery("notice_delete")
    void delete(String noticeId);
}
