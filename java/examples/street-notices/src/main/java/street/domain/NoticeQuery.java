package street.domain;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.util.List;
import java.util.Optional;

public interface NoticeQuery {
    int PER_PAGE = 20;

    @DbQuery(value = "notice_item", factory = NoticeFactory.class)
    Optional<Notice> item(String noticeId);

    /** Newest first. */
    @DbQuery(value = "notice_list", factory = NoticeFactory.class)
    @Pager(PER_PAGE)
    Pages<Notice> list();

    /** The newest notices, without counting them. */
    @DbQuery(value = "notice_latest", factory = NoticeFactory.class)
    List<Notice> latest(int limit);

    /** The notices the shop is in, newest first. */
    @DbQuery(value = "notice_list_by_shop", factory = NoticeFactory.class)
    @Pager(PER_PAGE)
    Pages<Notice> listByShop(int shopId);
}
