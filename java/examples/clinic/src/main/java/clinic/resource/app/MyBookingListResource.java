package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.BookingQuery;
import clinic.domain.BookingStatus;
import clinic.domain.CurrentUser;
import clinic.security.PatientOnly;
import java.time.LocalDate;
import java.util.List;

@ResourceUri("app://self/my-bookings")
class MyBookingListResource {
    record MyBookingList(List<MyBooking> bookings) {
    }

    record MyBooking(String bookingId, String doctorName, LocalDate date, String time, BookingStatus status) {
    }

    private final BookingQuery bookings;
    private final CurrentUser currentUser;

    MyBookingListResource(BookingQuery bookings, CurrentUser currentUser) {
        this.bookings = bookings;
        this.currentUser = currentUser;
    }

    @PatientOnly
    @Link(rel = "goBooking", href = "app://self/booking{?bookingId}")
    @Link(rel = "goSlotList", href = "app://self/slots")
    @JsonSchema("myBookingList.json")
    Resource<MyBookingList> onGet() {
        return Resource.ok(new MyBookingList(bookings.listOf(currentUser.get().id()).stream()
                .map(booking -> new MyBooking(booking.bookingId(), booking.doctorName(), booking.date(), booking.time(), booking.status()))
                .toList()));
    }
}
