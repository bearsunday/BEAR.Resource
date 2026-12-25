package approval.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/request-submit")
class RequestSubmitPage {
    private final ResourceClient client;

    RequestSubmitPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String requestId) {
        return client.request(Method.PUT, "app://self/request-submit",
                Form.of("requestId", requestId)).forward();
    }
}
