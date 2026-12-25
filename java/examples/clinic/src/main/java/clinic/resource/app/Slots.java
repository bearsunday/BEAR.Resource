package clinic.resource.app;

import bear.resource.Resource;
import clinic.domain.BookingQuery;
import clinic.domain.ClinicHours;
import clinic.domain.Doctor;
import clinic.domain.DoctorQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/** Whether a slot of a doctor can be booked, the same for the list, the questionnaire and the booking. */
@Component
class Slots {
    record Slot(String time, boolean open) {
    }

    private final DoctorQuery doctors;
    private final BookingQuery bookings;
    private final ClinicHours hours;

    Slots(DoctorQuery doctors, BookingQuery bookings, ClinicHours hours) {
        this.doctors = doctors;
        this.bookings = bookings;
        this.hours = hours;
    }

    Optional<Doctor> doctor(int doctorId) {
        return doctors.list().stream().filter(doctor -> doctor.doctorId() == doctorId).findFirst();
    }

    List<Slot> of(int doctorId, LocalDate date) {
        return hours.slots(date).stream()
                .map(time -> new Slot(time, !hours.hasStarted(date, time) && !hours.isTooFar(date) && !isTaken(doctorId, date, time)))
                .toList();
    }

    /** What the caller answers with the doctor when the slot can be booked, or else why it cannot. */
    <T> Resource<T> ifOpen(int doctorId, LocalDate date, String time, Function<Doctor, Resource<T>> answer) {
        var doctor = doctor(doctorId);
        if (doctor.isEmpty()) {
            return Problems.doctorNotFound();
        }

        if (!hours.slots(date).contains(time)) {
            return Problems.outOfHours(date, time);
        }

        if (hours.hasStarted(date, time)) {
            return Problems.slot(date, time, "その時間は、もう過ぎています");
        }

        if (hours.isTooFar(date)) {
            return Problems.slot(date, time, "予約は 30 日先まで受け付けています");
        }

        return isTaken(doctorId, date, time) ? Problems.taken(date, time) : answer.apply(doctor.get());
    }

    private boolean isTaken(int doctorId, LocalDate date, String time) {
        return bookings.day(date).stream().anyMatch(booking -> booking.doctorId() == doctorId && booking.time().equals(time));
    }
}
