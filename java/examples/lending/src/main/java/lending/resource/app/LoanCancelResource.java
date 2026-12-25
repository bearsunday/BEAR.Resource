package lending.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import lending.domain.LoanCommand;
import lending.domain.LoanStatus;
import lending.domain.Today;
import lending.security.SignedIn;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/loan-cancel")
class LoanCancelResource {
    private final VisibleLoans loans;
    private final LoanCommand command;
    private final Today today;

    LoanCancelResource(VisibleLoans loans, LoanCommand command, Today today) {
        this.loans = loans;
        this.command = command;
        this.today = today;
    }

    @SignedIn
    @Transactional
    Resource<Void> onPut(String loanId) {
        var loan = loans.item(loanId);
        if (loan.isEmpty()) {
            return Problems.loanNotFound(loanId);
        }

        var day = today.get();
        if (command.cancel(loanId, day) == 0 && loan.get().status() != LoanStatus.CANCELLED) {
            return Problems.notInThisState(loan.get(), day, "この予約は取り消せません");
        }

        return Resource.seeOther("/loan?loanId=" + loanId);
    }
}
