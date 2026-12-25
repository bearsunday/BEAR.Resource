package approval.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/request-reject")
class RequestRejectPage {
    private final ResourceClient client;

    RequestRejectPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String requestId, @Nullable String submittedAt, @Nullable String comment) {
        return Answer.to(client, Method.PUT, "app://self/request-reject",
                Answer.form("requestId", requestId, "submittedAt", submittedAt, "comment", comment));
    }
}
