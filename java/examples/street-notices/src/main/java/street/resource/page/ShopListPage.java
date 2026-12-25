package street.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/shops")
class ShopListPage {
    @Embed(rel = Embed.SELF, src = "app://self/shops")
    Resource<Void> onGet() {
        return Resource.empty();
    }
}
