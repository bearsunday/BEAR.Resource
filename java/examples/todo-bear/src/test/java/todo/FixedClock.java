package todo;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import todo.domain.IdGenerator;

/** The time and the ids of the stories. */
@TestConfiguration
class FixedClock {
    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-01-15T09:00:00Z"), ZoneOffset.UTC);
    }

    /** Ids in order, so that a golden names the todo a story makes. */
    @Bean
    @Primary
    SequentialIds sequentialIds() {
        return new SequentialIds();
    }

    static final class SequentialIds implements IdGenerator {
        private int count;

        @Override
        public String next() {
            return "00000000-0000-4000-8000-%012d".formatted(++count);
        }

        void reset() {
            count = 0;
        }
    }
}
