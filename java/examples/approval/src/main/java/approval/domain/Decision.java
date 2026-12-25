package approval.domain;

import org.jspecify.annotations.Nullable;

public record Decision(
        String decisionId, String requestId, String approverName, Verdict decision, @Nullable String comment, String decidedAt) {
}
