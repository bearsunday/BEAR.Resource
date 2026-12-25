package clinic.resource.app;

import clinic.domain.Booking;
import clinic.domain.BookingQuery;
import clinic.domain.CurrentUser;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The bookings that whoever is asking may see: a patient their own, the reception all. */
@Component
class Bookings {
    private final BookingQuery bookings;
    private final CurrentUser currentUser;

    Bookings(BookingQuery bookings, CurrentUser currentUser) {
        this.bookings = bookings;
        this.currentUser = currentUser;
    }

    Optional<Booking> item(String bookingId) {
        var user = currentUser.get();

        return user.isReception() ? bookings.item(bookingId) : bookings.itemOf(bookingId, user.id());
    }
}
