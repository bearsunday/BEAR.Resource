package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.BookingCommand;
import clinic.domain.IdGenerator;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/bookings")
class BookingsResource {
    record BookingRef(String bookingId) {
    }

    private final Slots slots;
    private final BookingCommand command;
    private final IdGenerator ids;

    BookingsResource(Slots slots, BookingCommand command, IdGenerator ids) {
        this.slots = slots;
        this.command = command;
        this.ids = ids;
    }

    @JsonSchema(value = "bookingRef.json", params = "booking_create.json")
    Resource<BookingRef> onPost(
            int doctorId, LocalDate date, String time, String patientName, String phone, String symptoms, @Nullable String medicine) {
        return slots.ifOpen(doctorId, date, time, doctor -> {
            var bookingId = ids.next();
            var written = medicine == null || medicine.isBlank() ? null : medicine;
            // Someone may have been faster since the slot was found open; the statement knows
            if (command.add(bookingId, doctorId, date, time, patientName.strip(), phone, symptoms, written) == 0) {
                return Problems.taken(date, time);
            }

            return Resource.created("/booking?bookingId=" + bookingId, new BookingRef(bookingId));
        });
    }
}
