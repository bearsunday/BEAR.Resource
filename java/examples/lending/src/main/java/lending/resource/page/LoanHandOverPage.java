package lending.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/loan-hand-over")
class LoanHandOverPage {
    private final ResourceClient client;

    LoanHandOverPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String loanId) {
        return Answer.of(client.request(Method.PUT, "app://self/loan-hand-over", Map.of("loanId", loanId)));
    }
}
