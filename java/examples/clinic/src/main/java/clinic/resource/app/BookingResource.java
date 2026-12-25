package clinic.resource.app;

import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.Booking;
import clinic.domain.CurrentUser;
import clinic.security.SignedIn;

@ResourceUri("app://self/booking")
class BookingResource {
    private final Bookings bookings;
    private final CurrentUser currentUser;

    BookingResource(Bookings bookings, CurrentUser currentUser) {
        this.bookings = bookings;
        this.currentUser = currentUser;
    }

    @SignedIn
    @Link(rel = "doCancelBooking", href = "app://self/booking-cancel{?bookingId}", method = PUT)
    @Link(rel = "goSlotList", href = "app://self/slots{?doctorId,date}")
    @Link(rel = "goMyBookingList", href = "app://self/my-bookings")
    @JsonSchema(value = "booking.json", params = "booking_id.json")
    Resource<Booking> onGet(String bookingId) {
        return bookings.item(bookingId)
                .map(booking -> currentUser.get().isPatient() ? Resource.ok(booking) : Resource.ok(booking).withhold("goMyBookingList"))
                .orElseGet(Problems::bookingNotFound);
    }
}
