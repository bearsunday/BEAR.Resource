package approval.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import java.util.Map;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/request-attach")
class RequestAttachPage {
    private final ResourceClient client;

    RequestAttachPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String requestId, @Nullable UploadedFile attachment) {
        return Answer.to(client, Method.POST, "app://self/request-attach",
                Answer.form("requestId", requestId),
                attachment == null ? Map.of() : Map.of("attachment", attachment));
    }
}
