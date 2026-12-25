package sales.domain;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** The time the manager sees: to the minute, in Japan. */
@Component
public class JapanTime {
    private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(JAPAN);

    private final Clock clock;

    JapanTime(Clock clock) {
        this.clock = clock;
    }

    public String apply(String time) {
        return FORMAT.format(Instant.parse(time));
    }

    public LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), JAPAN);
    }
}
