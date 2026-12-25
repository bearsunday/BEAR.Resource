package clinic.domain;

import bear.mediaquery.DbQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingQuery {
    /** Whosever it is. Only for the reception. */
    @DbQuery("booking_item")
    Optional<Booking> item(String bookingId);

    /** Nothing for a booking of someone else, or of nobody known. */
    @DbQuery("booking_item_of")
    Optional<Booking> itemOf(String bookingId, int patientId);

    /** Latest first, the cancelled ones too. */
    @DbQuery("booking_list_of")
    List<Booking> listOf(int patientId);

    /** Of every doctor, by time and doctor, without the cancelled ones. */
    @DbQuery("booking_day")
    List<Booking> day(LocalDate date);
}
