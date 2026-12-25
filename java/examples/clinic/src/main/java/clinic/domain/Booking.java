package clinic.domain;

import java.time.LocalDate;

/** @param time the start of the slot, as 09:30 */
public record Booking(
        String bookingId,
        int doctorId,
        String doctorName,
        LocalDate date,
        String time,
        String patientName,
        String phone,
        BookingStatus status) {
}
