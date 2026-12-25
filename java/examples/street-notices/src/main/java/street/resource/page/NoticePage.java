package street.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/notice")
class NoticePage {
    @Embed(rel = Embed.SELF, src = "app://self/notice{?noticeId}")
    Resource<Void> onGet(String noticeId) {
        return Resource.empty();
    }
}
