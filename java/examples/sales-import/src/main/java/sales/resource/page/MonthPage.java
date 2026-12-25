package sales.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/month")
class MonthPage {
    @Embed(rel = Embed.SELF, src = "app://self/month{?month}")
    Resource<Void> onGet(String month) {
        return Resource.empty();
    }
}
