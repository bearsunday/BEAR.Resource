package street.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import street.domain.NoticeWriter;

/** Deleting a notice that is already gone answers the same: the notice is not there. */
@ResourceUri("app://self/notice-delete")
class NoticeDeleteResource {
    private final NoticeWriter writer;

    NoticeDeleteResource(NoticeWriter writer) {
        this.writer = writer;
    }

    Resource<Void> onDelete(String noticeId) {
        writer.delete(noticeId);

        return Resource.seeOther("/office-notices");
    }
}
