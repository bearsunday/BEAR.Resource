package lending.resource.app;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.List;
import lending.domain.Loan;
import lending.domain.LoanState;
import org.jspecify.annotations.Nullable;

/** A loan as it is on a day. */
record LoanBody(
        String loanId,
        String equipmentId,
        String equipmentName,
        String borrowerName,
        String phone,
        LocalDate startOn,
        LocalDate endOn,
        LoanState state,
        long daysLate,
        @Nullable Obstacle obstacle,
        @Nullable LocalDate returnedOn) {
    enum Obstacle {
        @JsonProperty("broken") BROKEN,
        @JsonProperty("not_returned") NOT_RETURNED
    }

    static LoanBody of(Loan loan, LocalDate today) {
        var state = loan.state(today);

        return new LoanBody(
                loan.loanId(), loan.equipmentId(), loan.equipmentName(), loan.borrowerName(), loan.phone(), loan.startOn(), loan.endOn(),
                state, loan.daysLate(today), obstacle(loan, state), loan.returnedOn());
    }

    static List<LoanBody> of(List<Loan> loans, LocalDate today) {
        return loans.stream().map(loan -> of(loan, today)).toList();
    }

    /** Before its first day, a loan that is still out is in nobody's way. */
    private static @Nullable Obstacle obstacle(Loan loan, LoanState state) {
        if (state != LoanState.RESERVED && state != LoanState.READY) {
            return null;
        }

        if (loan.trouble() != null) {
            return Obstacle.BROKEN;
        }

        return state == LoanState.READY && loan.withAnother() ? Obstacle.NOT_RETURNED : null;
    }
}
