package street.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.CacheableResource;
import java.time.Instant;
import java.util.List;
import street.domain.NoticeQuery;
import street.domain.NoticeShopQuery;

@ResourceUri("app://self/notice")
@CacheableResource
class NoticeResource {
    record NoticeBody(String noticeId, String title, String body, Instant postedAt, List<ShopRef> shops) {
    }

    private final NoticeQuery notices;
    private final NoticeShopQuery noticeShops;

    NoticeResource(NoticeQuery notices, NoticeShopQuery noticeShops) {
        this.notices = notices;
        this.noticeShops = noticeShops;
    }

    @Link(rel = "goShop", href = "app://self/shop{?shopId}")
    @Link(rel = "goNoticeList", href = "app://self/notices")
    @Link(rel = "goShopList", href = "app://self/shops")
    @JsonSchema("notice.json")
    Resource<NoticeBody> onGet(String noticeId) {
        return notices.item(noticeId)
                .map(notice -> Resource.ok(new NoticeBody(
                        notice.noticeId(), notice.title(), notice.body(), notice.postedAt(),
                        ShopRef.ofNotice(noticeShops.list(List.of(noticeId))))))
                .orElseGet(() -> Problems.noticeNotFound(noticeId));
    }
}
