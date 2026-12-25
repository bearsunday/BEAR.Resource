package approval.domain;

import approval.domain.FakeData.UserRow;
import java.util.Optional;
import java.util.function.Predicate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeUsers implements UserQuery, UserCommand {
    private final FakeTables tables;

    FakeUsers(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public Optional<User> bySubject(String provider, String subject) {
        return find(user -> provider.equals(user.provider()) && subject.equals(user.subject()));
    }

    @Override
    public Optional<User> byEmail(String email) {
        return find(user -> user.email().equals(email) && user.subject() == null);
    }

    @Override
    public int bind(int userId, String provider, String subject) {
        var user = tables.users.get(userId);
        if (user == null || user.subject() != null) {
            return 0;
        }

        tables.users.put(userId, new UserRow(userId, user.name(), user.isApprover(), user.email(), provider, subject));

        return 1;
    }

    private Optional<User> find(Predicate<UserRow> condition) {
        return tables.users.values().stream()
                .filter(condition)
                .map(user -> new User(user.id(), user.name(), user.isApprover()))
                .findFirst();
    }
}
