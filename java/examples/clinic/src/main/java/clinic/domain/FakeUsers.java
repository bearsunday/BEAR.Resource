package clinic.domain;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeUsers implements UserQuery {
    private final FakeData data;

    FakeUsers(FakeData data) {
        this.data = data;
    }

    @Override
    public List<User> list() {
        return data.users();
    }
}
