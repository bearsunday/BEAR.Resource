package lending.resource.page;

import bear.resource.Embed;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/loans")
class LoansPage {
    private final ResourceClient client;

    LoansPage(ResourceClient client) {
        this.client = client;
    }

    @Embed(rel = Embed.SELF, src = "app://self/loans{?past,page}")
    Resource<Void> onGet(@Nullable String past, @Nullable String page) {
        return Resource.empty();
    }

    Resource<Object> onPost(String equipmentId, String startOn, String endOn) {
        return Answer.of(client.request(
                Method.POST, "app://self/loans", Map.of("equipmentId", equipmentId, "startOn", startOn, "endOn", endOn)));
    }
}
