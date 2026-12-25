package lending.resource.app;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lending.domain.Availability;
import lending.domain.CurrentUser;
import lending.domain.EquipmentQuery;
import lending.domain.IdGenerator;
import lending.domain.LoanCommand;
import lending.domain.LoanQuery;
import lending.domain.Today;
import lending.domain.UserQuery;
import lending.security.SignedIn;
import org.springframework.transaction.annotation.Transactional;

/** The reservations and loans of the one who asks. */
@ResourceUri("app://self/loans")
class LoansResource {
    record LoanList(boolean past, int page, int lastPage, List<LoanBody> loans) {
    }

    record LoanRef(String loanId) {
    }

    private final LoanQuery loans;
    private final LoanCommand command;
    private final EquipmentQuery equipments;
    private final UserQuery users;
    private final CurrentUser currentUser;
    private final IdGenerator ids;
    private final Today today;

    LoansResource(
            LoanQuery loans, LoanCommand command, EquipmentQuery equipments, UserQuery users, CurrentUser currentUser, IdGenerator ids, Today today) {
        this.loans = loans;
        this.command = command;
        this.equipments = equipments;
        this.users = users;
        this.currentUser = currentUser;
        this.ids = ids;
        this.today = today;
    }

    @SignedIn
    @Link(rel = "goLoan", href = "app://self/loan{?loanId}")
    @Link(rel = "goMyLoanList", href = "app://self/loans{?past}")
    @Link(rel = "goEquipmentList", href = "app://self/equipments")
    @JsonSchema("loanList.json")
    Resource<LoanList> onGet(@Default("false") boolean past, @Default("1") int page) {
        var day = today.get();
        var id = currentUser.get().id();
        var found = (past ? loans.past(id, day) : loans.current(id, day)).page(page);

        return Resource.ok(new LoanList(past, found.number(), found.last(), LoanBody.of(found.items(), day)));
    }

    /** The statement decides; what is read afterwards only says why it refused. */
    @SignedIn
    @Transactional
    @Link(rel = "goLoan", href = "app://self/loan{?loanId}")
    @JsonSchema("loanRef.json")
    Resource<LoanRef> onPost(String equipmentId, LocalDate startOn, LocalDate endOn) {
        var equipment = equipments.item(equipmentId);
        if (equipment.isEmpty()) {
            return Problems.equipmentNotFound(equipmentId);
        }

        var day = today.get();
        if (endOn.isBefore(startOn)) {
            return Problems.backwards();
        }

        if (startOn.isBefore(day) || startOn.isAfter(day.plusMonths(3))) {
            return Problems.badInput("借りる日は、今日から 3 か月先までにしてください");
        }

        if (ChronoUnit.DAYS.between(startOn, endOn) >= equipment.get().maxDays()) {
            return Problems.tooLong(equipment.get().maxDays());
        }

        var loanId = ids.next();
        var borrower = currentUser.get().id();
        if (command.reserve(loanId, equipmentId, borrower, startOn, endOn, day) == 0) {
            return equipment.get().trouble() == null && users.overdue(borrower, day) > 0
                    ? Problems.borrowerIsLate("予約できません")
                    : Problems.notReservable(equipmentId, Availability.of(equipment.get().trouble(), true));
        }

        return Resource.created("/loan?loanId=" + loanId, new LoanRef(loanId));
    }
}
