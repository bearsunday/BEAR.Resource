package lending.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/loan")
class LoanPage {
    @Embed(rel = Embed.SELF, src = "app://self/loan{?loanId}")
    Resource<Void> onGet(String loanId) {
        return Resource.empty();
    }
}
