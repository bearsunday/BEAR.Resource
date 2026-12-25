package approval.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/request-history")
class RequestHistoryPage {
    @Embed(rel = Embed.SELF, src = "app://self/request-history{?requestId}")
    Resource<Void> onGet(String requestId) {
        return Resource.empty();
    }
}
