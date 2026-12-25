package lending.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/equipments")
class EquipmentListPage {
    @Embed(rel = Embed.SELF, src = "app://self/equipments{?keyword,category,startOn,endOn,free,page}")
    Resource<Void> onGet(
            @Nullable String keyword, @Nullable String category, @Nullable String startOn, @Nullable String endOn, @Nullable String free, @Nullable String page) {
        return Resource.empty();
    }
}
