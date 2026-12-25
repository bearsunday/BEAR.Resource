package lending.domain;

import static java.util.Comparator.comparing;

import bear.mediaquery.Pages;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lending.domain.SampleRows.LoanRow;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeLoans implements LoanQuery, LoanCommand {
    private final FakeTables tables;
    private final UserQuery users;

    FakeLoans(FakeTables tables, UserQuery users) {
        this.tables = tables;
        this.users = users;
    }

    @Override
    public Optional<Loan> item(String loanId) {
        return tables.joined().filter(loan -> loan.loanId().equals(loanId)).findFirst();
    }

    @Override
    public Pages<Loan> current(int borrowerId, LocalDate today) {
        return Pages.of(byFirstDay(loan -> loan.borrowerId() == borrowerId && loan.isOpen(today)), 20);
    }

    @Override
    public Pages<Loan> past(int borrowerId, LocalDate today) {
        return Pages.of(tables.joined()
                .filter(loan -> loan.borrowerId() == borrowerId && !loan.isOpen(today))
                .sorted(comparing(Loan::startOn).reversed().thenComparing(Loan::loanId))
                .toList(), 20);
    }

    @Override
    public List<Loan> desk(LocalDate today) {
        return tables.joined()
                .filter(loan -> switch (loan.state(today)) {
                    case READY, OVERDUE -> true;
                    case LENT -> loan.endOn().equals(today);
                    case RESERVED, LAPSED, RETURNED, CANCELLED -> false;
                })
                .sorted(comparing(Loan::endOn).thenComparing(Loan::loanId))
                .toList();
    }

    @Override
    public List<Loan> ofEquipment(String equipmentId, LocalDate today) {
        return byFirstDay(loan -> loan.equipmentId().equals(equipmentId) && loan.isOpen(today));
    }

    @Override
    public int reserve(String loanId, String equipmentId, int borrowerId, LocalDate startOn, LocalDate endOn, LocalDate today) {
        var equipment = tables.equipments.get(equipmentId);
        if (equipment == null || equipment.trouble() != null || users.overdue(borrowerId, today) > 0
                || others(equipmentId, loanId).anyMatch(loan -> loan.takes(startOn, endOn, today))) {
            return 0;
        }

        tables.loans.put(loanId, new LoanRow(loanId, equipmentId, borrowerId, startOn, endOn, LoanStatus.RESERVED, null));

        return 1;
    }

    @Override
    public int cancel(String loanId, LocalDate today) {
        return change(loanId, loan -> loan.status() == LoanStatus.RESERVED && loan.isOpen(today), LoanStatus.CANCELLED, null, null);
    }

    @Override
    public int extend(String loanId, LocalDate endOn, LocalDate today) {
        return change(
                loanId,
                loan -> loan.state(today) == LoanState.LENT
                        && endOn.isAfter(loan.endOn())
                        && users.overdue(loan.borrowerId(), today) == 0
                        && others(loan.equipmentId(), loanId).noneMatch(other -> other.takes(loan.startOn(), endOn, today)),
                LoanStatus.LENT, endOn, null);
    }

    @Override
    public int handOver(String loanId, LocalDate today) {
        return change(
                loanId, loan -> loan.state(today) == LoanState.READY && loan.trouble() == null && !loan.withAnother(), LoanStatus.LENT, null, null);
    }

    @Override
    public int takeBack(String loanId, LocalDate today) {
        return change(loanId, loan -> loan.status() == LoanStatus.LENT, LoanStatus.RETURNED, null, today);
    }

    private List<Loan> byFirstDay(Predicate<Loan> condition) {
        return tables.joined().filter(condition).sorted(comparing(Loan::startOn).thenComparing(Loan::loanId)).toList();
    }

    private Stream<Loan> others(String equipmentId, String loanId) {
        return tables.joined().filter(loan -> loan.equipmentId().equals(equipmentId) && !loan.loanId().equals(loanId));
    }

    private int change(
            String loanId, Predicate<Loan> condition, LoanStatus status, @Nullable LocalDate endOn, @Nullable LocalDate returnedOn) {
        var loan = item(loanId).filter(condition);
        loan.ifPresent(found -> tables.loans.put(loanId, new LoanRow(
                loanId, found.equipmentId(), found.borrowerId(), found.startOn(), endOn == null ? found.endOn() : endOn, status, returnedOn)));

        return loan.isPresent() ? 1 : 0;
    }
}
