package approval.view;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** The time a page shows: to the minute, in Japan. */
@Component
public class JapanTime {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.of("Asia/Tokyo"));

    public String apply(String time) {
        return FORMAT.format(Instant.parse(time));
    }
}
