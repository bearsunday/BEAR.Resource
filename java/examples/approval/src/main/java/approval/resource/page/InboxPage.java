package approval.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/inbox")
class InboxPage {
    @Embed(rel = Embed.SELF, src = "app://self/inbox{?page}")
    Resource<Void> onGet(@Default("1") int page) {
        return Resource.empty();
    }
}
