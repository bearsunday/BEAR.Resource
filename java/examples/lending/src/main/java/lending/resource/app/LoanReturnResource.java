package lending.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import lending.domain.LoanCommand;
import lending.domain.LoanQuery;
import lending.domain.LoanStatus;
import lending.domain.Today;
import lending.security.StaffOnly;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/loan-return")
class LoanReturnResource {
    private final LoanQuery loans;
    private final LoanCommand command;
    private final Today today;

    LoanReturnResource(LoanQuery loans, LoanCommand command, Today today) {
        this.loans = loans;
        this.command = command;
        this.today = today;
    }

    @StaffOnly
    @Transactional
    Resource<Void> onPut(String loanId) {
        var loan = loans.item(loanId);
        if (loan.isEmpty()) {
            return Problems.loanNotFound(loanId);
        }

        var day = today.get();
        if (command.takeBack(loanId, day) == 0 && loan.get().status() != LoanStatus.RETURNED) {
            return Problems.notInThisState(loan.get(), day, "受け取れません");
        }

        return Resource.seeOther("/loan?loanId=" + loanId);
    }
}
