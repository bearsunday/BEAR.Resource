package street.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/notice-delete")
class NoticeDeletePage {
    private final ResourceClient client;

    NoticeDeletePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String noticeId) {
        return Answer.of(client.request(Method.DELETE, "app://self/notice-delete", Map.of("noticeId", noticeId)));
    }
}
