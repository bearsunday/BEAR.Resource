package lending.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/equipment-loans")
class EquipmentLoanListPage {
    @Embed(rel = Embed.SELF, src = "app://self/equipment-loans{?equipmentId}")
    Resource<Void> onGet(String equipmentId) {
        return Resource.empty();
    }
}
