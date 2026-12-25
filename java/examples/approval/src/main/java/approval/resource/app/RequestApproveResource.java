package approval.resource.app;

import approval.domain.Verdict;
import approval.security.ApproverOnly;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/request-approve")
class RequestApproveResource {
    private final Judge judge;

    RequestApproveResource(Judge judge) {
        this.judge = judge;
    }

    /** A blank comment, which a form sends when it is left alone, means none. */
    @ApproverOnly
    @Transactional
    @JsonSchema(params = "request_approve.json")
    Resource<Void> onPut(String requestId, String submittedAt, @Nullable String comment) {
        return judge.decide(
                Verdict.APPROVED, requestId, submittedAt, comment == null || comment.isBlank() ? null : comment, "承認できません");
    }
}
