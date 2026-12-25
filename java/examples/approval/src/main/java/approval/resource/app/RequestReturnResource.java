package approval.resource.app;

import approval.domain.Verdict;
import approval.security.ApproverOnly;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/request-return")
class RequestReturnResource {
    private final Judge judge;

    RequestReturnResource(Judge judge) {
        this.judge = judge;
    }

    @ApproverOnly
    @Transactional
    @JsonSchema(params = "request_return.json")
    Resource<Void> onPut(String requestId, String submittedAt, String comment) {
        return judge.decide(Verdict.RETURNED, requestId, submittedAt, comment, "差し戻せません");
    }
}
