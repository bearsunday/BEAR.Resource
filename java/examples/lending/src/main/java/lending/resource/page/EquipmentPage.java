package lending.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/equipment")
class EquipmentPage {
    @Embed(rel = Embed.SELF, src = "app://self/equipment{?equipmentId,startOn,endOn}")
    Resource<Void> onGet(String equipmentId, @Nullable String startOn, @Nullable String endOn) {
        return Resource.empty();
    }
}
