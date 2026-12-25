package lending.resource.app;

import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import lending.domain.Today;
import lending.security.SignedIn;

@ResourceUri("app://self/loan")
class LoanResource {
    private final VisibleLoans loans;
    private final Today today;

    LoanResource(VisibleLoans loans, Today today) {
        this.loans = loans;
        this.today = today;
    }

    @SignedIn
    @Link(rel = "doCancelLoan", href = "app://self/loan-cancel{?loanId}", method = PUT)
    @Link(rel = "doExtendLoan", href = "app://self/loan-extend{?loanId}", method = PUT)
    @Link(rel = "doHandOver", href = "app://self/loan-hand-over{?loanId}", method = PUT)
    @Link(rel = "doReturnLoan", href = "app://self/loan-return{?loanId}", method = PUT)
    @Link(rel = "goEquipment", href = "app://self/equipment{?equipmentId}")
    @Link(rel = "goMyLoanList", href = "app://self/loans")
    @Link(rel = "goDesk", href = "app://self/desk")
    @JsonSchema("loan.json")
    Resource<LoanBody> onGet(String loanId) {
        return loans.item(loanId)
                .map(loan -> Resource.ok(LoanBody.of(loan, today.get())))
                .orElseGet(() -> Problems.loanNotFound(loanId));
    }
}
