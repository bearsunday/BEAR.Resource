package clinic.resource.app;

import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.Booking;
import clinic.security.SignedIn;

@ResourceUri("app://self/booking")
class BookingResource {
    private final Bookings bookings;

    BookingResource(Bookings bookings) {
        this.bookings = bookings;
    }

    @SignedIn
    @Link(rel = "doCancelBooking", href = "app://self/booking-cancel{?bookingId}", method = PUT)
    @Link(rel = "goSlotList", href = "app://self/slots{?doctorId,date}")
    @Link(rel = "goMyBookingList", href = "app://self/my-bookings")
    @JsonSchema(value = "booking.json", params = "booking_id.json")
    Resource<Booking> onGet(String bookingId) {
        return bookings.item(bookingId).map(Resource::ok).orElseGet(Problems::bookingNotFound);
    }
}
