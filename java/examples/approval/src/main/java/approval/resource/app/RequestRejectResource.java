package approval.resource.app;

import approval.domain.Verdict;
import approval.security.ApproverOnly;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/request-reject")
class RequestRejectResource {
    private final Judge judge;

    RequestRejectResource(Judge judge) {
        this.judge = judge;
    }

    @ApproverOnly
    @Transactional
    @JsonSchema(params = "request_reject.json")
    Resource<Void> onPut(String requestId, String submittedAt, String comment) {
        return judge.decide(Verdict.REJECTED, requestId, submittedAt, comment, "却下できません");
    }
}
