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
        return Answer.to(client, Method.PUT, "app://self/request-submit",
                Answer.form("requestId", requestId));
    }
}
