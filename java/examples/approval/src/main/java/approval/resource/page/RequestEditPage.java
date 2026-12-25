package approval.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/request-edit")
class RequestEditPage {
    private final ResourceClient client;

    RequestEditPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String requestId, @Nullable String title, @Nullable String body, @Nullable String amount) {
        return client.request(Method.PUT, "app://self/request-edit",
                Form.of("requestId", requestId, "title", title, "body", body, "amount", amount)).forward();
    }
}
