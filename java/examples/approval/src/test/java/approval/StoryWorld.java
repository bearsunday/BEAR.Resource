package approval;

import approval.domain.CurrentUser;
import approval.domain.IdGenerator;
import approval.domain.User;
import bear.resource.ResourceException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Who acts, what time it is, and which ids are given in a story. */
@TestConfiguration
class StoryWorld {
    static final User HANAKO = new User(1, "山田花子", false);
    static final User TARO = new User(2, "佐藤太郎", true);
    static final User ICHIRO = new User(3, "鈴木一郎", true);
    static final User KEN = new User(4, "高橋健", false);
    static final User MAYU = new User(5, "渡辺真由", false);

    @Bean
    @Primary
    Actor actor() {
        return new Actor();
    }

    @Bean
    @Primary
    TickingClock tickingClock() {
        return new TickingClock();
    }

    @Bean
    @Primary
    SequentialIds sequentialIds() {
        return new SequentialIds();
    }

    static final class Actor implements CurrentUser {
        private volatile @Nullable User user;

        void is(@Nullable User user) {
            this.user = user;
        }

        @Override
        public User get() {
            var now = user;
            if (now == null) {
                throw new ResourceException(401, "Nobody is signed in");
            }

            return now;
        }
    }

    /** Each look is a minute later than the one before. */
    static final class TickingClock extends Clock {
        private static final Instant START = Instant.parse("2026-01-16T00:00:00.000001Z");
        private Instant now = START;

        void reset() {
            now = START;
        }

        @Override
        public synchronized Instant instant() {
            now = now.plus(Duration.ofMinutes(1));

            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    static final class SequentialIds implements IdGenerator {
        private int count;

        @Override
        public synchronized String next() {
            return "00000000-0000-4000-8000-%012d".formatted(++count);
        }

        synchronized void reset() {
            count = 0;
        }
    }
}
