package street.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/office-notice")
class OfficeNoticePage {
    @Embed(rel = Embed.SELF, src = "app://self/office-notice{?noticeId}")
    Resource<Void> onGet(String noticeId) {
        return Resource.empty();
    }
}
