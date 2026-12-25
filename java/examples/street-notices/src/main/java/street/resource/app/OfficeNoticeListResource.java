package street.resource.app;

import static bear.resource.Method.POST;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.Purge;
import java.time.Clock;
import java.util.List;
import street.domain.IdGenerator;
import street.domain.NoticeInput;
import street.domain.NoticeQuery;
import street.domain.NoticeWriter;
import street.domain.Shop;
import street.domain.ShopQuery;

@ResourceUri("app://self/office-notices")
class OfficeNoticeListResource {
    record OfficeNoticeListBody(int page, int lastPage, List<NoticeRows.Row> notices, List<ShopRef> shops) {
    }

    record NoticeRef(String noticeId) {
    }

    private final NoticeQuery notices;
    private final NoticeRows rows;
    private final ShopQuery shops;
    private final NoticeWriter writer;
    private final Clock clock;
    private final IdGenerator ids;

    OfficeNoticeListResource(NoticeQuery notices, NoticeRows rows, ShopQuery shops, NoticeWriter writer, Clock clock, IdGenerator ids) {
        this.notices = notices;
        this.rows = rows;
        this.shops = shops;
        this.writer = writer;
        this.clock = clock;
        this.ids = ids;
    }

    @Link(rel = "goOfficeNotice", href = "app://self/office-notice{?noticeId}")
    @Link(rel = "doCreateNotice", href = "app://self/office-notices", method = POST)
    @Link(rel = "goOfficeNoticeList", href = "app://self/office-notices{?page}")
    @Link(rel = "goNoticeList", href = "app://self/notices")
    @JsonSchema("officeNoticeList.json")
    Resource<OfficeNoticeListBody> onGet(@Default("1") int page) {
        var found = notices.list().page(page);

        return Resource.ok(new OfficeNoticeListBody(
                found.number(), found.last(), rows.of(found.items()), ShopRef.ofShops(shops.list())));
    }

    @Purge(uri = "app://self/notices")
    @Purge(uri = "app://self/notice-feed")
    @Purge(uri = "app://self/shop-notice-ids?shopId={shopIds}")
    @JsonSchema(value = "noticeRef.json", params = "notice_create.json")
    Resource<NoticeRef> onPost(NoticeInput input) {
        if (!shops.list().stream().map(Shop::shopId).toList().containsAll(input.shopIds())) {
            return Problems.shopNotFound(input.shopIds());
        }

        var noticeId = ids.next();
        writer.add(noticeId, input, clock.instant());

        return Resource.created("/office-notice?noticeId=" + noticeId, new NoticeRef(noticeId));
    }
}
