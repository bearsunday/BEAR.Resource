package approval.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/review")
class ReviewPage {
    @Embed(rel = Embed.SELF, src = "app://self/review{?requestId}")
    Resource<Void> onGet(String requestId) {
        return Resource.empty();
    }
}
