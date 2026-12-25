package lending.domain;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** The day at the community center. Nothing else reads the clock. */
@Component
public class Today {
    private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");
    private final Clock clock;

    Today(Clock clock) {
        this.clock = clock;
    }

    public LocalDate get() {
        return LocalDate.ofInstant(clock.instant(), JAPAN);
    }
}
