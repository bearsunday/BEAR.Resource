package street.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.Purge;
import street.domain.NoticeWriter;

/** Deleting a notice that is already gone answers the same: the notice is not there. */
@ResourceUri("app://self/notice-delete")
class NoticeDeleteResource {
    private final NoticeWriter writer;

    NoticeDeleteResource(NoticeWriter writer) {
        this.writer = writer;
    }

    @Purge(uri = "app://self/notices")
    @Purge(uri = "app://self/notice-feed")
    @Purge(uri = "app://self/notice?noticeId={noticeId}")
    Resource<Void> onDelete(String noticeId) {
        writer.delete(noticeId);

        return Resource.seeOther("/office-notices");
    }
}
