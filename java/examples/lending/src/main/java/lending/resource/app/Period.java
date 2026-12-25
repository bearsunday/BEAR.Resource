package lending.resource.app;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** The period equipment is looked at for, as it was asked for: either day may be missing. */
record Period(@Nullable LocalDate startOn, @Nullable LocalDate endOn) {
    private static final Period NONE = new Period(null, null);

    /** One day alone is a period of that day. A period that started before today is an old link, and is none. */
    static Period asked(@Nullable LocalDate startOn, @Nullable LocalDate endOn, LocalDate today) {
        var from = startOn != null ? startOn : endOn;

        return from == null || from.isBefore(today) ? NONE : new Period(from, endOn != null ? endOn : from);
    }

    LocalDate from(LocalDate today) {
        return startOn != null ? startOn : today;
    }

    LocalDate to(LocalDate today) {
        return endOn != null ? endOn : today;
    }

    boolean isBackwards() {
        return startOn != null && endOn != null && endOn.isBefore(startOn);
    }
}
