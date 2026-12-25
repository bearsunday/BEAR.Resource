package lending.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/loan-return")
class LoanReturnPage {
    private final ResourceClient client;

    LoanReturnPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String loanId) {
        return Answer.of(client.request(Method.PUT, "app://self/loan-return", Map.of("loanId", loanId)));
    }
}
