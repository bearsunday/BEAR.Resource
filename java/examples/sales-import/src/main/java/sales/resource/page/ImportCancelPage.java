package sales.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/import-cancel")
class ImportCancelPage {
    private final ResourceClient client;

    ImportCancelPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String importId) {
        return Answer.of(client.request(Method.DELETE, "app://self/import-cancel", Map.of("importId", importId)));
    }
}
