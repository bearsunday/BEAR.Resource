package lending.view;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import lending.domain.Today;
import org.springframework.stereotype.Component;

/** The days of a page. */
@Component
public class Days {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("M 月 d 日 (E)", Locale.JAPANESE);
    private final Today today;

    Days(Today today) {
        this.today = today;
    }

    public String apply(String day) {
        return FORMAT.format(LocalDate.parse(day));
    }

    /** The value of a date field. */
    public String getToday() {
        return today.get().toString();
    }

    public String getLastStart() {
        return today.get().plusMonths(3).toString();
    }

    public String after(String day, int days) {
        return LocalDate.parse(day).plusDays(days).toString();
    }
}
