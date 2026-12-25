package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.BookingCommand;
import clinic.domain.BookingStatus;
import clinic.security.SignedIn;

@ResourceUri("app://self/booking-cancel")
class BookingCancelResource {
    private final Bookings bookings;
    private final BookingCommand command;

    BookingCancelResource(Bookings bookings, BookingCommand command) {
        this.bookings = bookings;
        this.command = command;
    }

    /** Whether the booking may be seen comes before the change. */
    @SignedIn
    @JsonSchema(params = "booking_id.json")
    Resource<Void> onPut(String bookingId) {
        if (bookings.item(bookingId).isEmpty()) {
            return Problems.bookingNotFound();
        }

        if (command.cancel(bookingId) == 0) {
            var now = bookings.item(bookingId).orElseThrow();
            if (now.status() != BookingStatus.CANCELLED) {
                return Problems.state(now, "来院したあとの予約は、取り消せません");
            }
        }

        return Resource.seeOther("/booking?bookingId=" + bookingId);
    }
}
