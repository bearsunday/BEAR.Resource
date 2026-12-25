package street.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/shop")
class ShopPage {
    @Embed(rel = Embed.SELF, src = "app://self/shop{?shopId,page}")
    Resource<Void> onGet(int shopId, @Default("1") int page) {
        return Resource.empty();
    }
}
