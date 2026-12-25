package lending.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/equipment-trouble")
class EquipmentTroublePage {
    private final ResourceClient client;

    EquipmentTroublePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String equipmentId, String trouble) {
        return Answer.of(client.request(Method.PUT, "app://self/equipment-trouble", Map.of("equipmentId", equipmentId, "trouble", trouble)));
    }
}
