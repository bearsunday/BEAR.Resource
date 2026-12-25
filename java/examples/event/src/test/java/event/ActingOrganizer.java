package event;

import bear.resource.ResourceException;
import event.domain.CurrentOrganizer;
import event.domain.Organizer;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Who acts, for the tests that do not sign in over HTTP. */
@TestConfiguration
class ActingOrganizer {
    @Bean
    @Primary
    Actor actor() {
        return new Actor();
    }

    static final class Actor implements CurrentOrganizer {
        private volatile @Nullable Organizer organizer;

        void is(@Nullable Integer id) {
            organizer = id == null ? null : new Organizer(id, "主催者");
        }

        @Override
        public Organizer get() {
            var now = organizer;
            if (now == null) {
                throw new ResourceException(401, "Nobody is signed in");
            }

            return now;
        }
    }
}
