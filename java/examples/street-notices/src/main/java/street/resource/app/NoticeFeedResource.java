package street.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.CacheableResource;
import java.util.List;
import street.domain.NoticeQuery;

/** The newest notices for the homepage of the shopping street. */
@ResourceUri("app://self/notice-feed")
@CacheableResource
class NoticeFeedResource {
    private static final int SIZE = 10;

    record NoticeFeedBody(List<NoticeRows.Row> notices) {
    }

    private final NoticeQuery notices;
    private final NoticeRows rows;

    NoticeFeedResource(NoticeQuery notices, NoticeRows rows) {
        this.notices = notices;
        this.rows = rows;
    }

    @Link(rel = "goNotice", href = "app://self/notice{?noticeId}")
    @JsonSchema("noticeFeed.json")
    Resource<NoticeFeedBody> onGet() {
        return Resource.ok(new NoticeFeedBody(rows.of(notices.latest(SIZE))));
    }
}
