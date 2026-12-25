package lending.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/desk")
class DeskPage {
    @Embed(rel = Embed.SELF, src = "app://self/desk")
    Resource<Void> onGet() {
        return Resource.empty();
    }
}
