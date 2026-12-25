package approval.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/request-withdraw")
class RequestWithdrawPage {
    private final ResourceClient client;

    RequestWithdrawPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String requestId) {
        return client.request(Method.PUT, "app://self/request-withdraw",
                Form.of("requestId", requestId)).forward();
    }
}
