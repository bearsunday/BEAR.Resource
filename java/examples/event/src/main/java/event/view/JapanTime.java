package event.view;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** The time a page shows: to the minute, in Japan. */
@Component
public class JapanTime {
    private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd (E) HH:mm", Locale.JAPANESE).withZone(JAPAN);
    private static final DateTimeFormatter FIELD = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm").withZone(JAPAN);
    private final Clock clock;

    JapanTime(Clock clock) {
        this.clock = clock;
    }

    public String apply(String time) {
        return FORMAT.format(Instant.parse(time));
    }

    /** The value of a datetime-local field. */
    public String field(String time) {
        return FIELD.format(Instant.parse(time));
    }

    public boolean isPast(String time) {
        return !Instant.parse(time).isAfter(clock.instant());
    }
}
