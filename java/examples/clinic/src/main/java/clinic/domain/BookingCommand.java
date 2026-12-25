package clinic.domain;

import bear.mediaquery.DbQuery;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** Every write names the state it starts from, and answers 0 when it was another. */
public interface BookingCommand {
    /** Nothing when the doctor has a booking then. */
    @DbQuery("booking_add")
    int add(
            String bookingId,
            int doctorId,
            int patientId,
            LocalDate date,
            String time,
            String patientName,
            String phone,
            String symptoms,
            @Nullable String medicine);

    /** Only while it is booked. */
    @DbQuery("booking_cancel")
    int cancel(String bookingId);

    /** Only a booking of today. */
    @DbQuery("booking_arrive")
    int arrive(String bookingId, LocalDate today);

    /** Only after the patient arrived. */
    @DbQuery("booking_finish")
    int finish(String bookingId);
}
