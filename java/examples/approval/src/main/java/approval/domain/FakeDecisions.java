package approval.domain;

import static java.util.Comparator.comparing;

import approval.domain.FakeData.DecisionRow;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeDecisions implements DecisionQuery, DecisionCommand {
    private final FakeTables tables;

    FakeDecisions(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public List<Decision> list(String requestId) {
        return tables.decisions.values().stream()
                .filter(row -> row.requestId().equals(requestId))
                .sorted(comparing(DecisionRow::decidedAt))
                .map(row -> new Decision(row.decisionId(), row.requestId(), tables.nameOf(row.approverId()),
                        row.decision(), row.comment(), row.decidedAt()))
                .toList();
    }

    @Override
    public Optional<Decision> last(String requestId) {
        return list(requestId).reversed().stream().findFirst();
    }

    @Override
    public void add(
            String decisionId, String requestId, int approverId, Verdict decision, @Nullable String comment, String decidedAt) {
        tables.decisions.put(decisionId, new DecisionRow(decisionId, requestId, approverId, decision, comment, decidedAt));
    }
}
