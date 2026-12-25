package clinic.resource.app;

import static bear.resource.Method.POST;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import clinic.security.PatientOnly;
import java.time.LocalDate;

/** What a patient answers before booking the slot they chose. Refused before they write, when the slot is gone. */
@ResourceUri("app://self/questionnaire")
class QuestionnaireResource {
    record Questionnaire(int doctorId, String doctorName, LocalDate date, String time) {
    }

    private final Slots slots;

    QuestionnaireResource(Slots slots) {
        this.slots = slots;
    }

    @PatientOnly
    @Link(rel = "doBook", href = "app://self/bookings{?doctorId,date,time}", method = POST)
    @Link(rel = "goSlotList", href = "app://self/slots{?doctorId,date}")
    @JsonSchema(value = "questionnaire.json", params = "slot.json")
    Resource<Questionnaire> onGet(int doctorId, LocalDate date, String time) {
        return slots.ifOpen(doctorId, date, time, doctor -> Resource.ok(new Questionnaire(doctorId, doctor.doctorName(), date, time)));
    }
}
