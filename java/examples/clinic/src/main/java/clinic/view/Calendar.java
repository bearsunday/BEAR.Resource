package clinic.view;

import clinic.domain.ClinicHours;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** The days as a page shows them and leads to them. */
@Component
public class Calendar {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd (E)", Locale.JAPANESE);
    private final ClinicHours hours;

    Calendar(ClinicHours hours) {
        this.hours = hours;
    }

    public String label(String date) {
        return FORMAT.format(LocalDate.parse(date));
    }

    public boolean isToday(String date) {
        return LocalDate.parse(date).equals(hours.today());
    }

    /** The next day the clinic is open. */
    public String next(String date) {
        return open(LocalDate.parse(date), 1).toString();
    }

    public String previous(String date) {
        return open(LocalDate.parse(date), -1).toString();
    }

    /** The day before, unless nothing can be booked then any more. */
    public @Nullable String previousToBook(String date) {
        var previous = open(LocalDate.parse(date), -1);

        return previous.isBefore(hours.today()) ? null : previous.toString();
    }

    public @Nullable String nextToBook(String date) {
        var next = open(LocalDate.parse(date), 1);

        return hours.isTooFar(next) ? null : next.toString();
    }

    private static LocalDate open(LocalDate date, int step) {
        var day = date.plusDays(step);
        while (ClinicHours.isClosed(day)) {
            day = day.plusDays(step);
        }

        return day;
    }
}
