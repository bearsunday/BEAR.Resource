package street.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/notices")
class NoticeListPage {
    @Embed(rel = Embed.SELF, src = "app://self/notices{?page}")
    Resource<Void> onGet(@Default("1") int page) {
        return Resource.empty();
    }
}
