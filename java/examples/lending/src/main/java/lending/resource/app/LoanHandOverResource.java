package lending.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import lending.domain.LoanCommand;
import lending.domain.LoanQuery;
import lending.domain.LoanState;
import lending.domain.LoanStatus;
import lending.domain.Today;
import lending.security.StaffOnly;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/loan-hand-over")
class LoanHandOverResource {
    private final LoanQuery loans;
    private final LoanCommand command;
    private final Today today;

    LoanHandOverResource(LoanQuery loans, LoanCommand command, Today today) {
        this.loans = loans;
        this.command = command;
        this.today = today;
    }

    @StaffOnly
    @Transactional
    Resource<Void> onPut(String loanId) {
        var found = loans.item(loanId);
        if (found.isEmpty()) {
            return Problems.loanNotFound(loanId);
        }

        var loan = found.get();
        var day = today.get();
        if (command.handOver(loanId, day) == 0 && loan.status() != LoanStatus.LENT) {
            if (loan.state(day) != LoanState.READY) {
                return Problems.notInThisState(loan, day, "渡せません");
            }

            return Problems.because(loan, day, loan.trouble() != null ? "渡せません（壊れています）" : "まだ渡せません（前の人から返っていません）");
        }

        return Resource.seeOther("/loan?loanId=" + loanId);
    }
}
