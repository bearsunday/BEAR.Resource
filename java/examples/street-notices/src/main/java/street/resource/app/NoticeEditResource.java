package street.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.Purge;
import street.domain.NoticeInput;
import street.domain.NoticeWriter;
import street.domain.Shop;
import street.domain.ShopQuery;

/** Replaces the title, the body and the shops of a notice; the time it was posted stays. */
@ResourceUri("app://self/notice-edit")
class NoticeEditResource {
    private final ShopQuery shops;
    private final NoticeWriter writer;

    NoticeEditResource(ShopQuery shops, NoticeWriter writer) {
        this.shops = shops;
        this.writer = writer;
    }

    /** The shops it leaves are out of date with the notice itself; those it joins have a notice they did not have. */
    @Purge(uri = "app://self/notices")
    @Purge(uri = "app://self/notice-feed")
    @Purge(uri = "app://self/notice?noticeId={noticeId}")
    @Purge(uri = "app://self/shop-notice-ids?shopId={shopIds}")
    @JsonSchema(params = "notice_update.json")
    Resource<Void> onPut(String noticeId, NoticeInput input) {
        // Shops are only seeded, so checking them before the transaction cannot race a write
        if (!shops.list().stream().map(Shop::shopId).toList().containsAll(input.shopIds())) {
            return Problems.shopNotFound(input.shopIds());
        }

        return writer.update(noticeId, input)
                ? Resource.seeOther("/office-notice?noticeId=" + noticeId)
                : Problems.noticeNotFound(noticeId);
    }
}
