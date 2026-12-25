package sales.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/import")
class ImportPage {
    @Embed(rel = Embed.SELF, src = "app://self/import{?importId}")
    Resource<Void> onGet(String importId) {
        return Resource.empty();
    }
}
