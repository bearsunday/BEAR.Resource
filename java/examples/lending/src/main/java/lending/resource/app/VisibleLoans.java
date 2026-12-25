package lending.resource.app;

import java.util.Optional;
import lending.domain.CurrentUser;
import lending.domain.Loan;
import lending.domain.LoanQuery;
import org.springframework.stereotype.Component;

/** The loans the one who asks may see and change: their own, and all of them for the staff. */
@Component
class VisibleLoans {
    private final LoanQuery loans;
    private final CurrentUser currentUser;

    VisibleLoans(LoanQuery loans, CurrentUser currentUser) {
        this.loans = loans;
        this.currentUser = currentUser;
    }

    Optional<Loan> item(String loanId) {
        var user = currentUser.get();

        return loans.item(loanId).filter(loan -> user.isStaff() || loan.borrowerId() == user.id());
    }
}
