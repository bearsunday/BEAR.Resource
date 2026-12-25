package lending.domain;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeUsers implements UserQuery {
    private final FakeTables tables;

    FakeUsers(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public Optional<User> item(int id) {
        return Optional.ofNullable(tables.users.get(id));
    }

    @Override
    public int overdue(int id, LocalDate today) {
        return (int) tables.joined().filter(loan -> loan.borrowerId() == id && loan.state(today) == LoanState.OVERDUE).count();
    }
}
