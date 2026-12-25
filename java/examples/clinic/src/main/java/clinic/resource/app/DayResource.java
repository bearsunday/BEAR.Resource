package clinic.resource.app;

import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.Booking;
import clinic.domain.BookingQuery;
import clinic.domain.BookingStatus;
import clinic.domain.ClinicHours;
import clinic.security.ReceptionOnly;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What the reception works with. */
@ResourceUri("app://self/day")
class DayResource {
    record Day(LocalDate date, List<DayBooking> bookings) {
    }

    record DayBooking(String bookingId, String time, String doctorName, String patientName, String phone, BookingStatus status) {
        static DayBooking of(Booking booking) {
            return new DayBooking(booking.bookingId(), booking.time(), booking.doctorName(), booking.patientName(), booking.phone(), booking.status());
        }
    }

    private final BookingQuery bookings;
    private final ClinicHours hours;

    DayResource(BookingQuery bookings, ClinicHours hours) {
        this.bookings = bookings;
        this.hours = hours;
    }

    /** @param date today when it is left out */
    @ReceptionOnly
    @Link(rel = "goDay", href = "app://self/day{?date}")
    @Link(rel = "goBooking", href = "app://self/booking{?bookingId}")
    @Link(rel = "doArrive", href = "app://self/booking-arrive{?bookingId}", method = PUT)
    @Link(rel = "doFinish", href = "app://self/booking-finish{?bookingId}", method = PUT)
    @JsonSchema("day.json")
    Resource<Day> onGet(@Nullable LocalDate date) {
        var day = date == null ? hours.today() : date;

        return Resource.ok(new Day(day, bookings.day(day).stream().map(DayBooking::of).toList()));
    }
}
