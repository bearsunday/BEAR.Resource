package lending.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import lending.domain.EquipmentQuery;
import lending.domain.LoanCommand;
import lending.domain.LoanState;
import lending.domain.Today;
import lending.domain.UserQuery;
import lending.security.SignedIn;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/loan-extend")
class LoanExtendResource {
    private final VisibleLoans loans;
    private final LoanCommand command;
    private final EquipmentQuery equipments;
    private final UserQuery users;
    private final Today today;

    LoanExtendResource(VisibleLoans loans, LoanCommand command, EquipmentQuery equipments, UserQuery users, Today today) {
        this.loans = loans;
        this.command = command;
        this.equipments = equipments;
        this.users = users;
        this.today = today;
    }

    @SignedIn
    @Transactional
    Resource<Void> onPut(String loanId, LocalDate endOn) {
        var found = loans.item(loanId);
        if (found.isEmpty()) {
            return Problems.loanNotFound(loanId);
        }

        var loan = found.get();
        var day = today.get();
        if (loan.state(day) != LoanState.LENT) {
            return Problems.notInThisState(loan, day, "この貸し出しは延ばせません");
        }

        if (endOn.isBefore(loan.endOn())) {
            return Problems.badInput("返す日は、今の返す日より後にしてください");
        }

        var maxDays = equipments.item(loan.equipmentId()).orElseThrow().maxDays();
        if (ChronoUnit.DAYS.between(loan.startOn(), endOn) >= maxDays) {
            return Problems.tooLong(maxDays);
        }

        // The same day once more is the answer that was given before
        if (!endOn.equals(loan.endOn()) && command.extend(loanId, endOn, day) == 0) {
            return users.overdue(loan.borrowerId(), day) > 0
                    ? Problems.borrowerIsLate("延ばせません")
                    : Problems.because(loan, day, "延ばした期間に、次の予約が入っています");
        }

        return Resource.seeOther("/loan?loanId=" + loanId);
    }
}
