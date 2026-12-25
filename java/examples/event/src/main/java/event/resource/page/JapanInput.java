package event.resource.page;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import org.jspecify.annotations.Nullable;

/** The value of a datetime-local field, which is the time in Japan, as the app resources take a time. */
final class JapanInput {
    private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");

    private JapanInput() {
    }

    /** What is no such value goes on as it is, for the app resource to refuse; so does an empty one, as "-". */
    static @Nullable String toUtc(@Nullable String value) {
        if (value == null) {
            return null;
        }

        try {
            return LocalDateTime.parse(value).atZone(JAPAN).toInstant().toString();
        } catch (DateTimeParseException e) {
            return value.isBlank() ? "-" : value;
        }
    }
}
