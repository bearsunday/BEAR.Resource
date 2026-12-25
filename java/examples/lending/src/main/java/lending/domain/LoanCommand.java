package lending.domain;

import bear.mediaquery.DbQuery;
import java.time.LocalDate;

/** Every change names the states it starts from, and answers 0 when the loan was in none of them. */
public interface LoanCommand {
    /** Only for equipment that works and is free in the period, and for a borrower without an overdue loan. */
    @DbQuery("loan_reserve")
    int reserve(String loanId, String equipmentId, int borrowerId, LocalDate startOn, LocalDate endOn, LocalDate today);

    /** Only a reservation that has not lapsed. */
    @DbQuery("loan_cancel")
    int cancel(String loanId, LocalDate today);

    /** Only a loan that is out and not overdue, to a later day before the next reservation, and for a borrower without an overdue loan. */
    @DbQuery("loan_extend")
    int extend(String loanId, LocalDate endOn, LocalDate today);

    /** Only on a day of the reservation, while the equipment works and is with nobody. */
    @DbQuery("loan_hand_over")
    int handOver(String loanId, LocalDate today);

    /** Only a loan that is out, overdue or not. */
    @DbQuery("loan_return")
    int takeBack(String loanId, LocalDate today);
}
