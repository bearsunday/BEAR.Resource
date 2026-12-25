package street.resource.app;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.CacheableResource;
import java.time.Instant;
import java.util.List;
import street.domain.NoticeQuery;
import street.domain.ShopQuery;

@ResourceUri("app://self/shop")
@CacheableResource
class ShopResource {
    record Row(String noticeId, String title, Instant postedAt) {
    }

    record ShopBody(int shopId, String shopName, String shopIntro, int page, int lastPage, List<Row> notices) {
    }

    private final ShopQuery shops;
    private final NoticeQuery notices;

    ShopResource(ShopQuery shops, NoticeQuery notices) {
        this.shops = shops;
        this.notices = notices;
    }

    /** A kept page of a shop is out of date with any of its notices, on whichever page; the embed names them all. */
    @Link(rel = "goNotice", href = "app://self/notice{?noticeId}")
    @Link(rel = "goShop", href = "app://self/shop{?shopId,page}")
    @Link(rel = "goShopList", href = "app://self/shops")
    @Link(rel = "goNoticeList", href = "app://self/notices")
    @Embed(rel = "shopNoticeIds", src = "app://self/shop-notice-ids{?shopId}")
    @JsonSchema("shop.json")
    Resource<ShopBody> onGet(int shopId, @Default("1") int page) {
        var shop = shops.item(shopId).orElse(null);
        if (shop == null) {
            return Problems.shopNotFound(shopId);
        }

        var found = notices.listByShop(shopId).page(page);

        return Resource.ok(new ShopBody(
                shop.shopId(), shop.shopName(), shop.shopIntro(), found.number(), found.last(),
                found.items().stream().map(notice -> new Row(notice.noticeId(), notice.title(), notice.postedAt())).toList()));
    }
}
