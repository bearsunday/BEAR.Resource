package clinic.domain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** The memory and the database both start from it. The days in the files are counted from today, over the days the clinic is open. */
@Component
class FakeData {
    private final ClinicHours hours;

    FakeData(ClinicHours hours) {
        this.hours = hours;
    }

    record Row(@Nullable Integer patientId, Booking booking) {
    }

    private record BookingLine(
            String bookingId,
            @Nullable Integer patientId,
            int doctorId,
            int day,
            String time,
            String patientName,
            String phone,
            @Nullable String symptoms,
            @Nullable String medicine,
            BookingStatus status) {
    }

    List<Doctor> doctors() {
        return load("fake/doctor.jsonl", Doctor.class);
    }

    List<User> users() {
        return load("fake/user.jsonl", User.class);
    }

    /** The bookings with their patients, null for one from before the sign-in. */
    List<Row> bookings() {
        var names = doctors().stream().collect(Collectors.toMap(Doctor::doctorId, Doctor::doctorName));

        return load("fake/booking.jsonl", BookingLine.class).stream()
                .map(line -> new Row(line.patientId(), new Booking(
                        line.bookingId(), line.doctorId(), names.get(line.doctorId()), day(line.day()), line.time(), line.patientName(), line.phone(),
                        line.symptoms(), line.medicine(), line.status())))
                .toList();
    }

    private LocalDate day(int ahead) {
        return hours.today().datesUntil(hours.today().plusDays(ahead * 2L + 7))
                .filter(date -> !ClinicHours.isClosed(date)).skip(ahead).findFirst().orElseThrow();
    }

    private static <T> List<T> load(String path, Class<T> type) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).lines()
                    .map(line -> JsonMapper.shared().readValue(line, type)).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
