package clinic;

import bear.resource.ResourceException;
import clinic.domain.CurrentUser;
import clinic.domain.User;
import clinic.domain.UserQuery;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Who acts, for the tests that do not sign in over HTTP. */
@TestConfiguration
class ActingUser {
    static final int RECEPTION = 1;
    static final int TAKAHASHI = 2;
    static final int NAKAMURA = 4;

    @Bean
    @Primary
    Actor actor(UserQuery users) {
        return new Actor(users);
    }

    static final class Actor implements CurrentUser {
        private final UserQuery users;
        private volatile @Nullable Integer id;

        Actor(UserQuery users) {
            this.users = users;
        }

        void is(@Nullable Integer id) {
            this.id = id;
        }

        @Override
        public User get() {
            return users.list().stream().filter(user -> Integer.valueOf(user.id()).equals(id)).findFirst()
                    .orElseThrow(() -> new ResourceException(401, "Nobody is signed in"));
        }
    }
}
