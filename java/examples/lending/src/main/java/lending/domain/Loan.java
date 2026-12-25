package lending.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.jspecify.annotations.Nullable;

/**
 * A reservation and the loan it becomes.
 *
 * @param trouble of the equipment
 * @param withAnother another loan has the equipment out
 */
public record Loan(
        String loanId,
        String equipmentId,
        String equipmentName,
        @Nullable String trouble,
        int borrowerId,
        String borrowerName,
        String phone,
        LocalDate startOn,
        LocalDate endOn,
        LoanStatus status,
        @Nullable LocalDate returnedOn,
        boolean withAnother) {
    public LoanState state(LocalDate today) {
        return switch (status) {
            case RESERVED -> today.isBefore(startOn) ? LoanState.RESERVED : today.isAfter(endOn) ? LoanState.LAPSED : LoanState.READY;
            case LENT -> today.isAfter(endOn) ? LoanState.OVERDUE : LoanState.LENT;
            case RETURNED -> LoanState.RETURNED;
            case CANCELLED -> LoanState.CANCELLED;
        };
    }

    /** Neither returned, cancelled nor lapsed. */
    public boolean isOpen(LocalDate today) {
        return switch (state(today)) {
            case RESERVED, READY, LENT, OVERDUE -> true;
            case LAPSED, RETURNED, CANCELLED -> false;
        };
    }

    /** The last day the equipment is taken: an overdue loan keeps it until today. */
    public LocalDate takenUntil(LocalDate today) {
        return state(today) == LoanState.OVERDUE ? today : endOn;
    }

    /** Keeps the equipment on a day of the period, which starts today or later. */
    public boolean takes(LocalDate from, LocalDate to, LocalDate today) {
        return isOpen(today) && !startOn.isAfter(to) && !takenUntil(today).isBefore(from);
    }

    public long daysLate(LocalDate today) {
        return state(today) == LoanState.OVERDUE ? ChronoUnit.DAYS.between(endOn, today) : 0;
    }
}
