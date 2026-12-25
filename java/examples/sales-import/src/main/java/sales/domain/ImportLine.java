package sales.domain;

import org.jspecify.annotations.Nullable;

/** What became of one row. Only a failed row keeps its text and a reason. */
public record ImportLine(int rowNumber, Outcome outcome, @Nullable String rowText, @Nullable String failReason) {
    public enum Outcome { IMPORTED, DUPLICATE, FAILED }
}
