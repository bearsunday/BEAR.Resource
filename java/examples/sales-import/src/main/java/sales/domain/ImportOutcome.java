package sales.domain;

import java.util.List;
import sales.domain.ImportLine.Outcome;

/** What became of the rows of one import, in file order. */
public record ImportOutcome(List<ImportLine> lines) {
    public long importedCount() {
        return count(Outcome.IMPORTED);
    }

    public long duplicateCount() {
        return count(Outcome.DUPLICATE);
    }

    public List<ImportLine> failed() {
        return lines.stream().filter(line -> line.outcome() == Outcome.FAILED).toList();
    }

    private long count(Outcome outcome) {
        return lines.stream().filter(line -> line.outcome() == outcome).count();
    }
}
