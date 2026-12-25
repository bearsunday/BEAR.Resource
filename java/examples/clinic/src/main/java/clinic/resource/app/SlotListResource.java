package clinic.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.domain.ClinicHours;
import clinic.domain.Doctor;
import clinic.domain.DoctorQuery;
import clinic.security.OpenToAll;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/slots")
class SlotListResource {
    record SlotList(int doctorId, String doctorName, LocalDate date, List<Doctor> doctors, List<Slots.Slot> slots) {
    }

    private final DoctorQuery doctors;
    private final Slots slots;
    private final ClinicHours hours;

    SlotListResource(DoctorQuery doctors, Slots slots, ClinicHours hours) {
        this.doctors = doctors;
        this.slots = slots;
        this.hours = hours;
    }

    /**
     * @param doctorId the director when it is left out
     * @param date today when it is left out
     */
    @OpenToAll
    @Link(rel = "goSlotList", href = "app://self/slots{?doctorId,date}")
    @Link(rel = "goQuestionnaire", href = "app://self/questionnaire{?doctorId,date,time}")
    @Link(rel = "goMyBookingList", href = "app://self/my-bookings")
    @JsonSchema("slotList.json")
    Resource<SlotList> onGet(@Nullable Integer doctorId, @Nullable LocalDate date) {
        var all = doctors.list();
        var chosen = doctorId == null ? Optional.of(all.getFirst()) : slots.doctor(doctorId);
        var day = date == null ? hours.today() : date;

        return chosen
                .map(doctor -> Resource.ok(new SlotList(
                        doctor.doctorId(), doctor.doctorName(), day, all, slots.of(doctor.doctorId(), day))))
                .orElseGet(Problems::doctorNotFound);
    }
}
