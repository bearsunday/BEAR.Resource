package lending.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/loan-cancel")
class LoanCancelPage {
    private final ResourceClient client;

    LoanCancelPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String loanId) {
        return Answer.of(client.request(Method.PUT, "app://self/loan-cancel", Map.of("loanId", loanId)));
    }
}
