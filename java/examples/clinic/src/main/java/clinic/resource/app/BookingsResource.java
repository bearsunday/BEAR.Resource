package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.BookingCommand;
import clinic.domain.ClinicHours;
import clinic.domain.IdGenerator;
import java.time.LocalDate;

@ResourceUri("app://self/bookings")
class BookingsResource {
    record BookingRef(String bookingId) {
    }

    private final BookingCommand command;
    private final ClinicHours hours;
    private final IdGenerator ids;

    BookingsResource(BookingCommand command, ClinicHours hours, IdGenerator ids) {
        this.command = command;
        this.hours = hours;
        this.ids = ids;
    }

    @JsonSchema(value = "bookingRef.json", params = "booking_create.json")
    Resource<BookingRef> onPost(LocalDate date, String time, String patientName, String phone) {
        if (!hours.slots(date).contains(time)) {
            return Problems.outOfHours(date, time);
        }

        if (hours.hasStarted(date, time)) {
            return Problems.slot(date, time, "その時間は、もう過ぎています");
        }

        if (hours.isTooFar(date)) {
            return Problems.slot(date, time, "予約は 30 日先まで受け付けています");
        }

        var bookingId = ids.next();
        if (command.add(bookingId, date, time, patientName.strip(), phone) == 0) {
            return Problems.slot(date, time, "その時間は、もう埋まっています。ほかの時間を選んでください");
        }

        return Resource.created("/booking?bookingId=" + bookingId, new BookingRef(bookingId));
    }
}
