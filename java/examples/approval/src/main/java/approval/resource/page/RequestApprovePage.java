package approval.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/request-approve")
class RequestApprovePage {
    private final ResourceClient client;

    RequestApprovePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String requestId, @Nullable String submittedAt, @Nullable String comment) {
        return client.request(Method.PUT, "app://self/request-approve",
                Form.of("requestId", requestId, "submittedAt", submittedAt, "comment", comment)).forward();
    }
}
