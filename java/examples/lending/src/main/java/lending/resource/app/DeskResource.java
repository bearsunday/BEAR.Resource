package lending.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import java.util.List;
import lending.domain.LoanQuery;
import lending.domain.LoanState;
import lending.domain.Today;
import lending.security.StaffOnly;

/** What the desk has to do today. */
@ResourceUri("app://self/desk")
class DeskResource {
    record Desk(LocalDate today, List<LoanBody> ready, List<LoanBody> due, List<LoanBody> overdue) {
    }

    private final LoanQuery loans;
    private final Today today;

    DeskResource(LoanQuery loans, Today today) {
        this.loans = loans;
        this.today = today;
    }

    @StaffOnly
    @Link(rel = "goLoan", href = "app://self/loan{?loanId}")
    @Link(rel = "goEquipmentList", href = "app://self/equipments")
    @JsonSchema("desk.json")
    Resource<Desk> onGet() {
        var day = today.get();
        var all = LoanBody.of(loans.desk(day), day);

        return Resource.ok(new Desk(day, in(LoanState.READY, all), in(LoanState.LENT, all), in(LoanState.OVERDUE, all)));
    }

    private static List<LoanBody> in(LoanState state, List<LoanBody> loans) {
        return loans.stream().filter(loan -> loan.state() == state).toList();
    }
}
