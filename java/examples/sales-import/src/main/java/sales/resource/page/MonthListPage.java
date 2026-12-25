package sales.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/months")
class MonthListPage {
    @Embed(rel = Embed.SELF, src = "app://self/months{?page}")
    Resource<Void> onGet(@Default("1") int page) {
        return Resource.empty();
    }
}
