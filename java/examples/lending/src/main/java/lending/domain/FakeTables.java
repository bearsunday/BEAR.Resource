package lending.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** The tables in memory. For one user at a time. */
@Component
@Profile("fake")
class FakeTables implements SampleData {
    final Map<Integer, User> users = new LinkedHashMap<>();
    final Map<String, Equipment> equipments = new LinkedHashMap<>();
    final Map<String, SampleRows.LoanRow> loans = new LinkedHashMap<>();
    private final SampleRows rows;

    FakeTables(SampleRows rows) {
        this.rows = rows;
        reset();
    }

    @Override
    public final void reset() {
        users.clear();
        equipments.clear();
        loans.clear();
        rows.users().forEach(row -> users.put(row.id(), row));
        rows.equipments().forEach(row -> equipments.put(row.equipmentId(), row));
        rows.loans().forEach(row -> loans.put(row.loanId(), row));
    }

    @Override
    public List<User> people() {
        return rows.users();
    }

    /** Joined as the SQL joins them. */
    Stream<Loan> joined() {
        return loans.values().stream().map(row -> {
            var equipment = Objects.requireNonNull(equipments.get(row.equipmentId()));
            var user = Objects.requireNonNull(users.get(row.borrowerId()));

            return new Loan(
                    row.loanId(), row.equipmentId(), equipment.name(), equipment.trouble(), row.borrowerId(), user.name(), user.phone(),
                    row.startOn(), row.endOn(), row.status(), row.returnedOn(),
                    loans.values().stream().anyMatch(other -> other.equipmentId().equals(row.equipmentId())
                            && other.status() == LoanStatus.LENT && !other.loanId().equals(row.loanId())));
        });
    }
}
