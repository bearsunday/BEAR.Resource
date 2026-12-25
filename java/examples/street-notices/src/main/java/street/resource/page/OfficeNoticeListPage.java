package street.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.List;
import street.web.ListParameters;

@ResourceUri("page://self/office-notices")
class OfficeNoticeListPage {
    private final ResourceClient client;

    OfficeNoticeListPage(ResourceClient client) {
        this.client = client;
    }

    @Embed(rel = Embed.SELF, src = "app://self/office-notices{?page}")
    Resource<Void> onGet(@Default("1") int page) {
        return Resource.empty();
    }

    Resource<Object> onPost(String title, String body, @Default("") List<Integer> shopIds) {
        var query = ListParameters.of("shopIds", shopIds);
        query.put("title", title);
        query.put("body", body);

        return Answer.of(client.request(Method.POST, "app://self/office-notices", query));
    }
}
