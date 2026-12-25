package street.domain;

import bear.mediaquery.DbQuery;

public interface NoticeShopCommand {
    @DbQuery("notice_shop_clear")
    void clear(String noticeId);

    @DbQuery("notice_shop_link")
    void link(String noticeId, int shopId);
}
