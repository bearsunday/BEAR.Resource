package approval.domain;

import bear.mediaquery.RowFactory;
import org.jspecify.annotations.Nullable;

final class DecisionFactory implements RowFactory<DecisionFactory.Row, Decision> {
    /** @param name of the approver */
    record Row(String id, String requestId, String name, Verdict decision, @Nullable String comment, String decidedAt) {
    }

    @Override
    public Decision create(Row row) {
        return new Decision(row.id(), row.requestId(), row.name(), row.decision(), row.comment(), row.decidedAt());
    }
}
