package clinic.domain;

import bear.mediaquery.DbQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingQuery {
    @DbQuery("booking_item")
    Optional<Booking> item(String bookingId);

    /** By time, without the cancelled ones. */
    @DbQuery("booking_day")
    List<Booking> day(LocalDate date);
}
