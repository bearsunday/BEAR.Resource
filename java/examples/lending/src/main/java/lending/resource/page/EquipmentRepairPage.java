package lending.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/equipment-repair")
class EquipmentRepairPage {
    private final ResourceClient client;

    EquipmentRepairPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String equipmentId) {
        return Answer.of(client.request(Method.PUT, "app://self/equipment-repair", Map.of("equipmentId", equipmentId)));
    }
}
