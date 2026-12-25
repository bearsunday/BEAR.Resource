package approval.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/request")
class RequestPage {
    @Embed(rel = Embed.SELF, src = "app://self/request{?requestId}")
    Resource<Void> onGet(String requestId) {
        return Resource.empty();
    }
}
