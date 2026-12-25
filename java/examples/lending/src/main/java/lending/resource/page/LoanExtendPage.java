package lending.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/loan-extend")
class LoanExtendPage {
    private final ResourceClient client;

    LoanExtendPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String loanId, String endOn) {
        return Answer.of(client.request(Method.PUT, "app://self/loan-extend", Map.of("loanId", loanId, "endOn", endOn)));
    }
}
