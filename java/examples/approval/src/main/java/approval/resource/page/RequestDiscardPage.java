package approval.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/request-discard")
class RequestDiscardPage {
    private final ResourceClient client;

    RequestDiscardPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String requestId) {
        return client.request(Method.DELETE, "app://self/request-discard",
                Form.of("requestId", requestId)).forward();
    }
}
