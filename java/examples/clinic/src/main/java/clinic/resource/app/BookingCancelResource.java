package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.BookingCommand;
import clinic.domain.BookingQuery;
import clinic.domain.BookingStatus;

@ResourceUri("app://self/booking-cancel")
class BookingCancelResource {
    private final BookingQuery bookings;
    private final BookingCommand command;

    BookingCancelResource(BookingQuery bookings, BookingCommand command) {
        this.bookings = bookings;
        this.command = command;
    }

    @JsonSchema(params = "booking_id.json")
    Resource<Void> onPut(String bookingId) {
        if (command.cancel(bookingId) == 0) {
            var found = bookings.item(bookingId);
            if (found.isEmpty()) {
                return Problems.bookingNotFound();
            }

            if (found.get().status() != BookingStatus.CANCELLED) {
                return Problems.state(found.get(), "来院したあとの予約は、取り消せません");
            }
        }

        return Resource.seeOther("/booking?bookingId=" + bookingId);
    }
}
