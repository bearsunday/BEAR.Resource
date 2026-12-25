package street.resource.app;

import static bear.resource.Method.DELETE;
import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Instant;
import java.util.List;
import street.domain.NoticeQuery;
import street.domain.NoticeShop;
import street.domain.NoticeShopQuery;
import street.domain.ShopQuery;

@ResourceUri("app://self/office-notice")
class OfficeNoticeResource {
    /** @param shopIds the shops the notice is for, among all the {@code shops} */
    record OfficeNoticeBody(
            String noticeId, String title, String body, Instant postedAt, List<Integer> shopIds, List<ShopRef> shops) {
    }

    private final NoticeQuery notices;
    private final NoticeShopQuery noticeShops;
    private final ShopQuery shops;

    OfficeNoticeResource(NoticeQuery notices, NoticeShopQuery noticeShops, ShopQuery shops) {
        this.notices = notices;
        this.noticeShops = noticeShops;
        this.shops = shops;
    }

    @Link(rel = "doUpdateNotice", href = "app://self/notice-edit{?noticeId}", method = PUT)
    @Link(rel = "doDeleteNotice", href = "app://self/notice-delete{?noticeId}", method = DELETE)
    @Link(rel = "goNotice", href = "app://self/notice{?noticeId}")
    @Link(rel = "goOfficeNoticeList", href = "app://self/office-notices")
    @JsonSchema("officeNotice.json")
    Resource<OfficeNoticeBody> onGet(String noticeId) {
        return notices.item(noticeId)
                .map(notice -> Resource.ok(new OfficeNoticeBody(
                        notice.noticeId(), notice.title(), notice.body(), notice.postedAt(),
                        noticeShops.list(List.of(noticeId)).stream().map(NoticeShop::shopId).toList(),
                        ShopRef.ofShops(shops.list()))))
                .orElseGet(() -> Problems.noticeNotFound(noticeId));
    }
}
