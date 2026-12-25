package clinic;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Thursday 2026-01-15, 10:00 in Japan: the sample data counts its days from it. */
@TestConfiguration
class World {
    static final Instant START = Instant.parse("2026-01-15T01:00:00Z");

    @Bean
    @Primary
    MovableClock movableClock() {
        return new MovableClock();
    }

    static final class MovableClock extends Clock {
        private volatile Instant now = START;

        void at(Instant now) {
            this.now = now;
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }
    }
}
