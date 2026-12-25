package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.BookingCommand;
import clinic.domain.CurrentUser;
import clinic.domain.IdGenerator;
import clinic.security.PatientOnly;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/bookings")
class BookingsResource {
    record BookingRef(String bookingId) {
    }

    private final Slots slots;
    private final BookingCommand command;
    private final CurrentUser currentUser;
    private final IdGenerator ids;

    BookingsResource(Slots slots, BookingCommand command, CurrentUser currentUser, IdGenerator ids) {
        this.slots = slots;
        this.command = command;
        this.currentUser = currentUser;
        this.ids = ids;
    }

    @PatientOnly
    @JsonSchema(value = "bookingRef.json", params = "booking_create.json")
    Resource<BookingRef> onPost(
            int doctorId, LocalDate date, String time, String symptoms, @Nullable String medicine) {
        return slots.ifOpen(doctorId, date, time, doctor -> {
            var patient = currentUser.get();
            var bookingId = ids.next();
            var written = medicine == null || medicine.isBlank() ? null : medicine;
            // Someone may have been faster since the slot was found open; the statement knows
            if (command.add(bookingId, doctorId, patient.id(), date, time, patient.name(), patient.phone(), symptoms, written) == 0) {
                return Problems.taken(date, time);
            }

            return Resource.created("/booking?bookingId=" + bookingId, new BookingRef(bookingId));
        });
    }
}
