package street.resource.app;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.CacheableResource;
import java.util.List;
import street.domain.NoticeQuery;

@ResourceUri("app://self/notices")
@CacheableResource
class NoticeListResource {
    record NoticeListBody(int page, int lastPage, List<NoticeRows.Row> notices) {
    }

    private final NoticeQuery notices;
    private final NoticeRows rows;

    NoticeListResource(NoticeQuery notices, NoticeRows rows) {
        this.notices = notices;
        this.rows = rows;
    }

    @Link(rel = "goNotice", href = "app://self/notice{?noticeId}")
    @Link(rel = "goShop", href = "app://self/shop{?shopId}")
    @Link(rel = "goNoticeList", href = "app://self/notices{?page}")
    @Link(rel = "goShopList", href = "app://self/shops")
    @Link(rel = "goOfficeNoticeList", href = "app://self/office-notices")
    @JsonSchema("noticeList.json")
    Resource<NoticeListBody> onGet(@Default("1") int page) {
        var found = notices.list().page(page);

        return Resource.ok(new NoticeListBody(found.number(), found.last(), rows.of(found.items())));
    }
}
