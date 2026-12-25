package clinic.resource.app;

import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.Booking;
import clinic.domain.BookingQuery;

@ResourceUri("app://self/booking")
class BookingResource {
    private final BookingQuery bookings;

    BookingResource(BookingQuery bookings) {
        this.bookings = bookings;
    }

    @Link(rel = "doCancelBooking", href = "app://self/booking-cancel{?bookingId}", method = PUT)
    @Link(rel = "goSlotList", href = "app://self/slots{?doctorId,date}")
    @JsonSchema(value = "booking.json", params = "booking_id.json")
    Resource<Booking> onGet(String bookingId) {
        return bookings.item(bookingId).map(Resource::ok).orElseGet(Problems::bookingNotFound);
    }
}
