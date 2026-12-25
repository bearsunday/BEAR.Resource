package approval.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/attachment")
class AttachmentPage {
    @Embed(rel = Embed.SELF, src = "app://self/attachment{?attachmentId}")
    Resource<Void> onGet(String attachmentId) {
        return Resource.empty();
    }
}
