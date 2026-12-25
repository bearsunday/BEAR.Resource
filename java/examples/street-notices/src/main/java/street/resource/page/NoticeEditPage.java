package street.resource.page;

import bear.resource.Default;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.List;
import street.web.ListParameters;

@ResourceUri("page://self/notice-edit")
class NoticeEditPage {
    private final ResourceClient client;

    NoticeEditPage(ResourceClient client) {
        this.client = client;
    }

    /** No shop checked sends none: the notice is then for the whole street. */
    Resource<Object> onPost(String noticeId, String title, String body, @Default("") List<Integer> shopIds) {
        var query = ListParameters.of("shopIds", shopIds);
        query.put("noticeId", noticeId);
        query.put("title", title);
        query.put("body", body);

        return Answer.of(client.request(Method.PUT, "app://self/notice-edit", query));
    }
}
