package street.domain;

import bear.mediaquery.DbQuery;
import java.util.List;

public interface NoticeShopQuery {
    /**
     * The shops of the notices, in shop order.
     *
     * @param noticeIds at least one
     */
    @DbQuery("notice_shop_list")
    List<NoticeShop> list(List<String> noticeIds);

    @DbQuery("notice_id_list_by_shop")
    List<String> noticeIdsOf(int shopId);
}
