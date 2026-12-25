package clinic.resource.app;

import static bear.resource.Method.POST;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.Booking;
import clinic.domain.BookingQuery;
import clinic.domain.ClinicHours;
import clinic.domain.Doctor;
import clinic.domain.DoctorQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/slots")
class SlotListResource {
    record SlotList(int doctorId, String doctorName, LocalDate date, List<Doctor> doctors, List<Slot> slots) {
    }

    record Slot(String time, boolean open) {
    }

    private final DoctorQuery doctors;
    private final BookingQuery bookings;
    private final ClinicHours hours;

    SlotListResource(DoctorQuery doctors, BookingQuery bookings, ClinicHours hours) {
        this.doctors = doctors;
        this.bookings = bookings;
        this.hours = hours;
    }

    /**
     * @param doctorId the director when it is left out
     * @param date today when it is left out
     */
    @Link(rel = "goSlotList", href = "app://self/slots{?doctorId,date}")
    @Link(rel = "doBook", href = "app://self/bookings{?doctorId,date}", method = POST)
    @JsonSchema("slotList.json")
    Resource<SlotList> onGet(@Nullable Integer doctorId, @Nullable LocalDate date) {
        var all = doctors.list();
        var doctor = all.stream().filter(one -> doctorId == null || one.doctorId() == doctorId).findFirst();
        if (doctor.isEmpty()) {
            return Problems.doctorNotFound();
        }

        var id = doctor.get().doctorId();
        var day = date == null ? hours.today() : date;
        var taken = bookings.day(day).stream().filter(booking -> booking.doctorId() == id).map(Booking::time).collect(Collectors.toSet());

        return Resource.ok(new SlotList(id, doctor.get().doctorName(), day, all, hours.slots(day).stream()
                .map(time -> new Slot(time, !taken.contains(time) && !hours.hasStarted(day, time) && !hours.isTooFar(day)))
                .toList()));
    }
}
