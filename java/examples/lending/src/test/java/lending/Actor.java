package lending;

import bear.resource.ResourceException;
import lending.domain.CurrentUser;
import lending.domain.User;
import lending.domain.UserQuery;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Who acts, for the tests that do not sign in over HTTP. */
@TestConfiguration
class Actor {
    @Bean
    @Primary
    Acting acting(UserQuery users) {
        return new Acting(users);
    }

    static final class Acting implements CurrentUser {
        private final UserQuery users;
        private volatile @Nullable Integer id;

        Acting(UserQuery users) {
            this.users = users;
        }

        void is(@Nullable Integer id) {
            this.id = id;
        }

        @Override
        public User get() {
            var now = id;
            if (now == null) {
                throw new ResourceException(401, "Nobody is signed in");
            }

            return users.item(now).orElseThrow();
        }
    }
}
