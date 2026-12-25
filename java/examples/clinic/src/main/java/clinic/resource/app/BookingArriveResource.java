package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.BookingCommand;
import clinic.domain.BookingQuery;
import clinic.domain.BookingStatus;
import clinic.domain.ClinicHours;
import clinic.security.ReceptionOnly;

@ResourceUri("app://self/booking-arrive")
class BookingArriveResource {
    private final BookingQuery bookings;
    private final BookingCommand command;
    private final ClinicHours hours;

    BookingArriveResource(BookingQuery bookings, BookingCommand command, ClinicHours hours) {
        this.bookings = bookings;
        this.command = command;
        this.hours = hours;
    }

    @ReceptionOnly
    @JsonSchema(params = "booking_id.json")
    Resource<Void> onPut(String bookingId) {
        var changed = command.arrive(bookingId, hours.today());
        var found = bookings.item(bookingId);
        if (found.isEmpty()) {
            return Problems.bookingNotFound();
        }

        if (changed == 0 && found.get().status() != BookingStatus.ARRIVED) {
            return Problems.state(found.get(), switch (found.get().status()) {
                case BOOKED, ARRIVED -> "今日の予約ではありません";
                case FINISHED -> "診察は、もう終わっています";
                case CANCELLED -> "この予約は取り消されています";
            });
        }

        return Resource.seeOther("/day?date=" + found.get().date());
    }
}
