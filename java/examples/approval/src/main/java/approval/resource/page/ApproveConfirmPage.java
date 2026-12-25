package approval.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/approve-confirm")
class ApproveConfirmPage {
    @Embed(rel = Embed.SELF, src = "app://self/approve-confirm{?requestId,submittedAt}")
    Resource<Void> onGet(String requestId, String submittedAt) {
        return Resource.empty();
    }
}
