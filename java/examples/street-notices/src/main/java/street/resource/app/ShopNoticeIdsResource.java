package street.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.CacheableResource;
import bear.resource.cache.DependsOnResource;
import java.util.List;
import street.domain.NoticeShopQuery;

/** Every notice of a shop, on all its pages, for the shop to depend on; no page links here. */
@ResourceUri("app://self/shop-notice-ids")
@CacheableResource
class ShopNoticeIdsResource {
    record ShopNoticeIdsBody(List<String> noticeIds) {
    }

    private final NoticeShopQuery noticeShops;

    ShopNoticeIdsResource(NoticeShopQuery noticeShops) {
        this.noticeShops = noticeShops;
    }

    @DependsOnResource(uri = "app://self/notice?noticeId={noticeIds}")
    Resource<ShopNoticeIdsBody> onGet(int shopId) {
        return Resource.ok(new ShopNoticeIdsBody(noticeShops.noticeIdsOf(shopId)));
    }
}
