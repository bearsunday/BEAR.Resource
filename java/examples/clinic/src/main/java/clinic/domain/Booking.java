package clinic.domain;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * @param time the start of the slot, as 09:30
 * @param symptoms null for a booking from before the questionnaire
 */
public record Booking(
        String bookingId,
        int doctorId,
        String doctorName,
        LocalDate date,
        String time,
        String patientName,
        String phone,
        @Nullable String symptoms,
        @Nullable String medicine,
        BookingStatus status) {
}
