package approval.domain;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** The one form of a time in the tables and the API: RFC 3339 in UTC, always with six digits of a second. */
@Component
public class Timestamp {
    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS'Z'").withZone(ZoneOffset.UTC);

    private final Clock clock;

    Timestamp(Clock clock) {
        this.clock = clock;
    }

    public String now() {
        return format(clock.instant());
    }

    static String format(Instant instant) {
        return FORMAT.format(instant);
    }
}
