package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.BookingCommand;
import clinic.domain.BookingQuery;
import clinic.domain.BookingStatus;
import clinic.security.ReceptionOnly;

@ResourceUri("app://self/booking-finish")
class BookingFinishResource {
    private final BookingQuery bookings;
    private final BookingCommand command;

    BookingFinishResource(BookingQuery bookings, BookingCommand command) {
        this.bookings = bookings;
        this.command = command;
    }

    @ReceptionOnly
    @JsonSchema(params = "booking_id.json")
    Resource<Void> onPut(String bookingId) {
        var changed = command.finish(bookingId);
        var found = bookings.item(bookingId);
        if (found.isEmpty()) {
            return Problems.bookingNotFound();
        }

        if (changed == 0 && found.get().status() != BookingStatus.FINISHED) {
            return Problems.state(found.get(), "まだ来院していません");
        }

        return Resource.seeOther("/day?date=" + found.get().date());
    }
}
