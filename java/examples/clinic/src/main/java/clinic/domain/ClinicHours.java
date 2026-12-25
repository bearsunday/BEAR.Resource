package clinic.domain;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Component;

/** When the clinic is open, in Japan. */
@Component
public class ClinicHours {
    public static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");
    private static final int DAYS_AHEAD = 30;
    private static final List<String> SLOTS = List.of(
            "09:00", "09:30", "10:00", "10:30", "11:00", "11:30", "14:00", "14:30", "15:00", "15:30", "16:00", "16:30");

    private final Clock clock;

    ClinicHours(Clock clock) {
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock.withZone(JAPAN));
    }

    /** The starts of the slots, none on a closed day. */
    public List<String> slots(LocalDate date) {
        return isClosed(date) ? List.of() : SLOTS;
    }

    public static boolean isClosed(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    public boolean hasStarted(LocalDate date, String time) {
        return !LocalDateTime.of(date, LocalTime.parse(time)).isAfter(LocalDateTime.now(clock.withZone(JAPAN)));
    }

    public boolean isTooFar(LocalDate date) {
        return date.isAfter(today().plusDays(DAYS_AHEAD));
    }
}
