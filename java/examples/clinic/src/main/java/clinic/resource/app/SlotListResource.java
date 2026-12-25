package clinic.resource.app;

import static bear.resource.Method.POST;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.Booking;
import clinic.domain.BookingQuery;
import clinic.domain.ClinicHours;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/slots")
class SlotListResource {
    record SlotList(LocalDate date, List<Slot> slots) {
    }

    record Slot(String time, boolean open) {
    }

    private final BookingQuery bookings;
    private final ClinicHours hours;

    SlotListResource(BookingQuery bookings, ClinicHours hours) {
        this.bookings = bookings;
        this.hours = hours;
    }

    /** @param date today when it is left out */
    @Link(rel = "goSlotList", href = "app://self/slots{?date}")
    @Link(rel = "doBook", href = "app://self/bookings{?date}", method = POST)
    @JsonSchema("slotList.json")
    Resource<SlotList> onGet(@Nullable LocalDate date) {
        var day = date == null ? hours.today() : date;
        var taken = bookings.day(day).stream().map(Booking::time).collect(Collectors.toSet());

        return Resource.ok(new SlotList(day, hours.slots(day).stream()
                .map(time -> new Slot(time, !taken.contains(time) && !hours.hasStarted(day, time) && !hours.isTooFar(day)))
                .toList()));
    }
}
