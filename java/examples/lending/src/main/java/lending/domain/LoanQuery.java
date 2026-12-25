package lending.domain;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LoanQuery {
    @DbQuery("loan_item")
    Optional<Loan> item(String loanId);

    /** What is not over, by the first day. */
    @DbQuery("loan_current")
    @Pager(20)
    Pages<Loan> current(int borrowerId, LocalDate today);

    /** What is over, the latest first day first. */
    @DbQuery("loan_past")
    @Pager(20)
    Pages<Loan> past(int borrowerId, LocalDate today);

    /** To hand over today, and out with a last day that is today or was before. */
    @DbQuery("loan_desk")
    List<Loan> desk(LocalDate today);

    /** What is not over, by the first day. */
    @DbQuery("loan_of_equipment")
    List<Loan> ofEquipment(String equipmentId, LocalDate today);
}
