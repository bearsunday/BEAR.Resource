package approval.domain;

import bear.mediaquery.DbQuery;
import org.jspecify.annotations.Nullable;

/** A decision is only ever added. */
public interface DecisionCommand {
    @DbQuery("decision_add")
    void add(String decisionId, String requestId, int approverId, Verdict decision, @Nullable String comment, String decidedAt);
}
