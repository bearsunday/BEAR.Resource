package street.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import street.domain.NoticeShopQuery;

/** Every notice of a shop, on all its pages, for the shop to depend on; no page links here. */
@ResourceUri("app://self/shop-notice-ids")
class ShopNoticeIdsResource {
    record NoticeId(String noticeId) {
    }

    record ShopNoticeIdsBody(List<NoticeId> notices) {
    }

    private final NoticeShopQuery noticeShops;

    ShopNoticeIdsResource(NoticeShopQuery noticeShops) {
        this.noticeShops = noticeShops;
    }

    Resource<ShopNoticeIdsBody> onGet(int shopId) {
        return Resource.ok(new ShopNoticeIdsBody(noticeShops.noticeIdsOf(shopId).stream().map(NoticeId::new).toList()));
    }
}
